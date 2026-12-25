package dev.effect.mixin.client;

import dev.effect.client.Smoothing;
import dev.effect.EffectConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Smooth biome fog: the base fog colour is taken from the environment at the
 * camera (biome fog, weather, sky mix) and can step abruptly when the sampled
 * biome or weather changes. Keeps an eased copy of the last colour and blends
 * toward the new one each frame (~0.08 per frame), so borders between biomes
 * fade instead of flashing. Gated by {@code smoothBiomeFog}.
 */
@Mixin(FogRenderer.class)
public class FogRendererMixin {

    @Unique
    private boolean effect$fogColorInitialized;

    @Unique
    private long effect$lastNanos;

    @Unique
    private float effect$smoothFogR;

    @Unique
    private float effect$smoothFogG;

    @Unique
    private float effect$smoothFogB;

    @Redirect(method = "computeFogColor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/fog/environment/FogEnvironment;getBaseColor(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/client/Camera;IF)I"))
    private int effect$smoothBiomeFog(FogEnvironment environment, ClientLevel level, Camera camera, int renderDistance, float partialTicks) {
        int target = environment.getBaseColor(level, camera, renderDistance, partialTicks);
        if (!EffectConfig.get().smoothBiomeFog) {
            return target;
        }
        float tr = ARGB.red(target);
        float tg = ARGB.green(target);
        float tb = ARGB.blue(target);
        float blend = Smoothing.factor(Smoothing.secondsSince(this.effect$lastNanos), Smoothing.TAU_COLOR);
        this.effect$lastNanos = System.nanoTime();
        if (!this.effect$fogColorInitialized) {
            this.effect$smoothFogR = tr;
            this.effect$smoothFogG = tg;
            this.effect$smoothFogB = tb;
            this.effect$fogColorInitialized = true;
        } else {
            this.effect$smoothFogR += (tr - this.effect$smoothFogR) * blend;
            this.effect$smoothFogG += (tg - this.effect$smoothFogG) * blend;
            this.effect$smoothFogB += (tb - this.effect$smoothFogB) * blend;
        }
        return ARGB.color(
                ARGB.alpha(target),
                Math.round(this.effect$smoothFogR),
                Math.round(this.effect$smoothFogG),
                Math.round(this.effect$smoothFogB)
        );
    }
}
