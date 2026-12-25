package dev.effect.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.effect.EffectConfig;
import dev.effect.client.DynamicLights;
import dev.effect.client.GlowingOres;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Dynamic lights: fold the client-side dynamic light level into the block
 * half of the packed light coordinate (format sky &lt;&lt; 20 | block
 * &lt;&lt; 4, see LightCoordsUtil: pack = block &lt;&lt; 4 | sky &lt;&lt;
 * 20). The emissive full-bright shortcut and vanilla levels are passed
 * through when no source contributes.
 *
 * <p>Final 26.2 computes per-block mesh light in
 * {@code LightCoordsUtil.getLightCoords(BrightnessGetter, BlockAndLightGetter,
 * BlockState, BlockPos)} (the snapshot-era
 * {@code LevelRenderer#getLightCoords(...)} no longer exists). Positions are
 * absolute world coordinates there, so DynamicLights.blockLightAt works
 * directly. The fold is idempotent: once folded, the block nibble is already
 * >= the dynamic level and the second pass returns the value unchanged.
 */
@Mixin(LightCoordsUtil.class)
public class LightCoordsUtilMixin {

    @ModifyReturnValue(
            method = "getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
            at = @At("RETURN")
    )
    private static int effect$dynamicLight(
            int packed, LightCoordsUtil.BrightnessGetter getter, BlockAndLightGetter level, BlockState state, BlockPos pos) {
        if (packed == 15728880) {
            return packed;
        }
        EffectConfig config = EffectConfig.get();
        int block = (packed >> 4) & 15;
        int best = block;
        if (config.dynamicLights) {
            int dynamic = DynamicLights.blockLightAt(pos.getX(), pos.getY(), pos.getZ());
            if (dynamic > best) {
                best = dynamic;
            }
        }
        if (config.glowingOres) {
            int glow = GlowingOres.level(state);
            if (glow > best) {
                best = glow;
            }
        }
        if (best <= block) {
            return packed;
        }
        return (packed & ~0xF0) | (best << 4);
    }
}
