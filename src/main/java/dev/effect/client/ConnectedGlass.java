package dev.effect.client;

import dev.effect.EffectConfig;
import dev.effect.EffectMod;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Connected-glass texturing (CTM): for every edge of a glass face, if the
 * neighbouring block ACROSS THAT EDGE is the same glass, the frame line on
 * that edge is cropped away — two adjacent glass blocks lose the border
 * between them while outer edges keep their outline.
 *
 * <p>This is applied through the SAME mechanism Continuity uses for resource
 * packs on 26.2: fabric's renderer API. The old approach wrapped vanilla's
 * {@code ModelBlockRenderer.putQuadWithTint}, but fabric-api redirects that
 * call away entirely (its SectionCompilerMixin routes chunk block rendering
 * through AltModelBlockRenderer + QuadEmitter), so vanilla hooks here are
 * dead code. Inside the fabric pipeline the wrapped model pushes a
 * {@code QuadTransform} during {@code emitQuads}, which is exactly what
 * Continuity's CtmBlockStateModel does.
 *
 * <p>UV axes per face follow vanilla {@code FaceBakery.defaultFaceUV} (the
 * directions in {@link #EDGE_NEIGHBORS}); quad UVs are atlas-space values
 * baked via {@code sprite.getU(local)} with a normalized 0..1 argument.
 * Glass detection uses registry NAMES (glass / tinted_glass /
 * *_stained_glass), stable across mappings and forks. Panes and bars are
 * intentionally left vanilla: their sub-UV quads would need their own tile
 * logic. The first decisions of a session are logged so latest.log alone
 * shows where a problem sits.
 */
public final class ConnectedGlass {

    /** Vanilla glass keeps its frame in the outer 3/16 of the texture. */
    private static final float CROP = 3.0F / 16.0F;

    /**
     * For each face: the world-direction neighbour across the u=0, u=1,
     * v=0 and v=1 edges (derived from FaceBakery.defaultFaceUV).
     */
    private static final Map<Direction, Direction[]> EDGE_NEIGHBORS = Map.of(
            Direction.DOWN, new Direction[]{Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH},
            Direction.UP, new Direction[]{Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH},
            Direction.NORTH, new Direction[]{Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN},
            Direction.SOUTH, new Direction[]{Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN},
            Direction.WEST, new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN},
            Direction.EAST, new Direction[]{Direction.SOUTH, Direction.NORTH, Direction.UP, Direction.DOWN}
    );

    /** 0 = full-cube glass, 1 = pane/bars (not wrapped), -1 = not glass-like. Cached per block. */
    private static final Map<Block, Integer> GLASS_KINDS = new ConcurrentHashMap<>();

    private static int debugLines;

    private ConnectedGlass() {
    }

    static int glassKind(Block block) {
        return GLASS_KINDS.computeIfAbsent(block, b -> {
            Identifier id = BuiltInRegistries.BLOCK.getKey(b);
            String path = id == null ? "" : id.getPath();
            if (path.equals("iron_bars") || path.endsWith("glass_pane")) {
                return 1;
            }
            if (path.equals("glass") || path.equals("tinted_glass") || path.endsWith("stained_glass")) {
                return 0;
            }
            return -1;
        });
    }

    private static void debug(String message) {
        if (debugLines < 32) {
            debugLines++;
            EffectMod.LOGGER.debug("[Effect] glass: {}", message);
        }
    }

    private static String pathOf(Block block) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        return id == null ? "" : id.getPath();
    }

    /**
     * Fabric {@code QuadTransform} body: removes the frame line from every
     * edge of the quad that touches same-glass neighbours, and also removes
     * the diagonal glint "dots" near connected edges (user request).
     *
     * <p>The glass texture (Effect override of the real 26.2 asset, see
     * tools/make_glass.py) is: 1px frame at the border + two small faded
     * diagonal streaks at texels 2-3 (top-left) and 12-13 (bottom-right).
     * Per axis:
     * <ul>
     *   <li>no edge connected -> full range (vanilla look, small dots);</li>
     *   <li>one edge connected -> crop from that side past its streak
     *       cluster ([4/16 .. 1] for u0, [0 .. 12/16] for u1), keeping the
     *       opposite side fully vanilla;</li>
     *   <li>both edges connected -> interior plain range [4/16 .. 12/16]
     *       (no frame, no dots on that axis).</li>
     * </ul>
     * Always returns {@code true} (keep the quad); only texture coordinates
     * change.
     */
    public static boolean transformQuad(MutableQuadView quad, SpriteFinder finder, BlockAndTintGetter level,
                                        BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (glassKind(block) != 0) {
            return true;
        }
        Direction face = quad.nominalFace();
        Direction[] edges = EDGE_NEIGHBORS.get(face);
        if (edges == null) {
            return true;
        }
        boolean cropU0 = level.getBlockState(pos.relative(edges[0])).is(block);
        boolean cropU1 = level.getBlockState(pos.relative(edges[1])).is(block);
        boolean cropV0 = level.getBlockState(pos.relative(edges[2])).is(block);
        boolean cropV1 = level.getBlockState(pos.relative(edges[3])).is(block);
        if (!cropU0 && !cropU1 && !cropV0 && !cropV1) {
            return true;
        }
        TextureAtlasSprite sprite = finder.find(quad);
        float u0 = sprite.getU(0.0F);
        float u1 = sprite.getU(1.0F);
        float v0 = sprite.getV(0.0F);
        float v1 = sprite.getV(1.0F);
        float[] uRange = axisRange(cropU0, cropU1);
        float[] vRange = axisRange(cropV0, cropV1);
        for (int vertex = 0; vertex < 4; vertex++) {
            float lu = (quad.u(vertex) - u0) / (u1 - u0);
            float lv = (quad.v(vertex) - v0) / (v1 - v0);
            quad.uv(vertex,
                    u0 + (uRange[0] + lu * (uRange[1] - uRange[0])) * (u1 - u0),
                    v0 + (vRange[0] + lv * (vRange[1] - vRange[0])) * (v1 - v0));
        }
        // Build the message only while the debug budget is left: this runs per quad.
        if (debugLines < 32) {
            debug("CROP " + pathOf(block) + " face=" + face
                    + " edges(u0,u1,v0,v1)=" + cropU0 + "," + cropU1 + "," + cropV0 + "," + cropV1
                    + " at " + pos.getX() + "," + pos.getY() + "," + pos.getZ());
        }
        return true;
    }

    /**
     * Interior plain range of the glass texture (no frame, no glint dots).
     * The Effect glass override (tools/make_glass.py) keeps the vanilla
     * frame and shrinks the streaks to texels 2-3 and 12-13, so the clean
     * interior starts at 4/16 and ends at 12/16.
     */
    private static final float PLAIN_LO = 4.0F / 16.0F;
    private static final float PLAIN_HI = 12.0F / 16.0F;

    private static float[] axisRange(boolean loConnected, boolean hiConnected) {
        if (loConnected && hiConnected) {
            return new float[]{PLAIN_LO, PLAIN_HI};
        }
        if (loConnected) {
            return new float[]{PLAIN_LO, 1.0F};
        }
        if (hiConnected) {
            return new float[]{0.0F, PLAIN_HI};
        }
        return new float[]{0.0F, 1.0F};
    }
}
