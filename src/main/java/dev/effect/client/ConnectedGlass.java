package dev.effect.client;

import dev.effect.EffectConfig;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Connected-glass texturing (CTM): when a glass face is fully surrounded on
 * its own plane by same-block glass, the quad is copied with its UVs cropped
 * past the frame, so the interior of a glass wall/floor reads as one seamless
 * pane instead of a grid of block borders. Boundary faces keep the vanilla
 * frame, so glass structures still have a visible outline.
 *
 * <p>Vanilla bakes UVs as {@code sprite.getU(local)} with {@code local} in
 * 0..1 (FaceBakery divides model UVs by 16), so the crop is an affine map in
 * local space that stays inside the sprite in atlas space. Quads are shared
 * between chunk builds and threads: this class never mutates them, it only
 * returns copies.
 */
public final class ConnectedGlass {

    /** Vanilla glass keeps its frame in the outer 3/16 of the texture. */
    private static final float CROP = 3.0F / 16.0F;
    private static final float SCALE = 10.0F / 16.0F;

    private ConnectedGlass() {
    }

    /**
     * Returns a frame-cropped copy of {@code quad} when the face lies in the
     * middle of a same-block transparent surface; otherwise the quad is
     * returned unchanged. Glass PANES (IronBarsBlock — glass panes, stained
     * panes, iron bars) crop every face of a pane that connects to at least
     * one same-block neighbour: pane arms map the full texture, so the same
     * affine crop removes their frame line too.
     */
    public static BakedQuad cropIfSurrounded(BakedQuad quad, BlockAndTintGetter level, BlockState state, BlockPos pos) {
        if (!EffectConfig.get().connectedGlass) {
            return quad;
        }
        boolean transparent = state.getBlock() instanceof TransparentBlock;
        boolean pane = state.getBlock() instanceof IronBarsBlock;
        if (!transparent && !pane) {
            return quad;
        }
        Direction face = quad.direction();
        if (pane) {
            boolean connected = false;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (level.getBlockState(pos.relative(direction)).is(state.getBlock())) {
                    connected = true;
                    break;
                }
            }
            if (!connected) {
                return quad;
            }
        } else {
            for (Direction direction : Direction.values()) {
                if (direction == face || direction == face.getOpposite()) {
                    continue;
                }
                if (!level.getBlockState(pos.relative(direction)).is(state.getBlock())) {
                    return quad;
                }
            }
        }
        TextureAtlasSprite sprite = quad.materialInfo().sprite();
        return new BakedQuad(
                quad.position0(), quad.position1(), quad.position2(), quad.position3(),
                cropUv(quad.packedUV0(), sprite),
                cropUv(quad.packedUV1(), sprite),
                cropUv(quad.packedUV2(), sprite),
                cropUv(quad.packedUV3(), sprite),
                quad.direction(),
                quad.materialInfo()
        );
    }

    private static long cropUv(long packedUv, TextureAtlasSprite sprite) {
        float u = UVPair.unpackU(packedUv);
        float v = UVPair.unpackV(packedUv);
        // Affine in atlas space: map local [0,1] to [CROP, CROP + SCALE].
        float croppedU = sprite.getU(CROP) + (u - sprite.getU(0.0F)) * SCALE;
        float croppedV = sprite.getV(CROP) + (v - sprite.getV(0.0F)) * SCALE;
        return UVPair.pack(croppedU, croppedV);
    }
}
