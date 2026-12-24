package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Scales the water tint alpha down before it enters the baked fluid mesh,
 * so still and flowing water render transparent. The result is part of the
 * chunk section mesh: no per-frame animation and no remeshing loop, which
 * keeps the change compatible with async section building (including
 * Sodium's chunk engine).
 */
@Mixin(FluidRenderer.class)
public class FluidRendererMixin {

    /** Alpha applied to the water tint; 140/255 keeps shapes readable below. */
    private static final int EFFECT_WATER_ALPHA = 140;

    @Redirect(
            method = "tesselate",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/color/block/BlockTintSource;colorInWorld(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;)I"
            )
    )
    private int effect$transparentWater(BlockTintSource tintSource, BlockState blockState, BlockAndTintGetter level, BlockPos pos) {
        int color = tintSource.colorInWorld(blockState, level, pos);
        if (EffectConfig.get().transparentWater && blockState.getFluidState().is(FluidTags.WATER)) {
            int alpha = color >>> 24;
            // Some tint sources return RGB only (alpha 0); treat that as opaque.
            int scaled = alpha == 0
                    ? EFFECT_WATER_ALPHA
                    : Math.max(1, alpha * EFFECT_WATER_ALPHA / 255);
            return (color & 0x00FFFFFF) | (scaled << 24);
        }
        return color;
    }
}
