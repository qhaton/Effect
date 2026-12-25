package dev.effect.client;

import dev.effect.EffectConfig;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;

/**
 * Connected-glass texturing (CTM): for every edge of a glass face, if the
 * neighbouring block ACROSS THAT EDGE is the same glass, the frame line on
 * that edge is cropped away — so two adjacent glass blocks lose the border
 * between them while outer edges keep their outline. UV ranges are remapped
 * per axis (still an affine map, so the interior texture stays inside the
 * sprite).
 *
 * <p>Axis orientation per face follows vanilla
 * {@code FaceBakery.defaultFaceUV} (model UV units /16, full-cube glass
 * models have no UV rotation):
 * u=0/u=1 and v=0/v=1 face the directions listed in
 * {@link #EDGE_NEIGHBORS}. Vanilla bakes UVs as
 * {@code sprite.getU(local)} (local 0..1), i.e. atlas coordinates — the
 * remap below works in atlas space via the sprite getters. Panes
 * (IronBarsBlock: glass/stained panes, iron bars) use sub-UV quads, so they
 * keep the simpler whole-crop rule: connected horizontally on any side ->
 * all four edges cropped. Quads are shared between chunk builds and
 * threads: this class never mutates them, it only returns copies.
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

    private ConnectedGlass() {
    }

    /**
     * Returns a frame-cropped copy of {@code quad} when the face's edges
     * touch same-block glass; otherwise the quad is returned unchanged.
     */
    public static BakedQuad cropIfSurrounded(BakedQuad quad, BlockAndTintGetter level, BlockState state, BlockPos pos) {
        if (!EffectConfig.get().connectedGlass) {
            return quad;
        }
        Block block = state.getBlock();
        boolean pane = block instanceof IronBarsBlock;
        if (!pane && !(block instanceof TransparentBlock)) {
            return quad;
        }
        boolean cropU0;
        boolean cropU1;
        boolean cropV0;
        boolean cropV1;
        if (pane) {
            boolean connected = false;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (level.getBlockState(pos.relative(direction)).is(block)) {
                    connected = true;
                    break;
                }
            }
            if (!connected) {
                return quad;
            }
            cropU0 = cropU1 = cropV0 = cropV1 = true;
        } else {
            Direction[] edges = EDGE_NEIGHBORS.get(quad.direction());
            if (edges == null) {
                return quad;
            }
            cropU0 = level.getBlockState(pos.relative(edges[0])).is(block);
            cropU1 = level.getBlockState(pos.relative(edges[1])).is(block);
            cropV0 = level.getBlockState(pos.relative(edges[2])).is(block);
            cropV1 = level.getBlockState(pos.relative(edges[3])).is(block);
            if (!cropU0 && !cropU1 && !cropV0 && !cropV1) {
                return quad;
            }
        }
        TextureAtlasSprite sprite = quad.materialInfo().sprite();
        float u0 = sprite.getU(0.0F);
        float u1 = sprite.getU(1.0F);
        float v0 = sprite.getV(0.0F);
        float v1 = sprite.getV(1.0F);
        float luMin = cropU0 ? CROP : 0.0F;
        float luMax = cropU1 ? 1.0F - CROP : 1.0F;
        float lvMin = cropV0 ? CROP : 0.0F;
        float lvMax = cropV1 ? 1.0F - CROP : 1.0F;
        return new BakedQuad(
                quad.position0(), quad.position1(), quad.position2(), quad.position3(),
                remap(quad.packedUV0(), u0, u1, v0, v1, luMin, luMax, lvMin, lvMax),
                remap(quad.packedUV1(), u0, u1, v0, v1, luMin, luMax, lvMin, lvMax),
                remap(quad.packedUV2(), u0, u1, v0, v1, luMin, luMax, lvMin, lvMax),
                remap(quad.packedUV3(), u0, u1, v0, v1, luMin, luMax, lvMin, lvMax),
                quad.direction(),
                quad.materialInfo()
        );
    }

    /** Maps the sprite-local [0,1] range onto [luMin,luMax]x[lvMin,lvMax] in atlas space. */
    private static long remap(long packedUv, float u0, float u1, float v0, float v1, float luMin, float luMax, float lvMin, float lvMax) {
        float u = UVPair.unpackU(packedUv);
        float v = UVPair.unpackV(packedUv);
        float lu = (u - u0) / (u1 - u0);
        float lv = (v - v0) / (v1 - v0);
        return UVPair.pack(
                u0 + (luMin + lu * (luMax - luMin)) * (u1 - u0),
                v0 + (lvMin + lv * (lvMax - lvMin)) * (v1 - v0)
        );
    }
}
