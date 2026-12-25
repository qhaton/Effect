package dev.effect.mixin.client;

import dev.effect.client.Smoothing;
import dev.effect.EffectConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.util.ARGB;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Smooth biome sky: the sky color comes from the SKY_COLOR environment
 * attribute at the camera and steps abruptly when the sampled biome changes
 * (e.g. plains -> desert). Keeps an eased copy of the last color and blends
 * toward the new one each frame (~0.08 per frame), so biome borders fade
 * gradient-style instead of snapping. Gated by {@code smoothBiomeFog}
 * (same "smooth biome colors" switch as the fog easing).
 */
@Mixin(SkyRenderer.class)
public class SkyRendererMixin {

    @Unique
    private boolean effect$skyColorInitialized;

    @Unique
    private long effect$lastNanos;

    @Unique
    private float effect$skyR;

    @Unique
    private float effect$skyG;

    @Unique
    private float effect$skyB;

    @Redirect(
            method = "extractRenderState(Lnet/minecraft/client/multiplayer/ClientLevel;FLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V",
            require = 0,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/EnvironmentAttributeProbe;getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;F)Ljava/lang/Object;"
            )
    )
    @SuppressWarnings({"unchecked", "rawtypes"})
    private Object effect$smoothSkyColor(EnvironmentAttributeProbe probe, EnvironmentAttribute attribute, float partialTicks) {
        Object value = probe.getValue(attribute, partialTicks);
        if (attribute != EnvironmentAttributes.SKY_COLOR || !EffectConfig.get().smoothBiomeFog) {
            return value;
        }
        int color = (Integer) value;
        float tr = ARGB.red(color);
        float tg = ARGB.green(color);
        float tb = ARGB.blue(color);
        float blend = Smoothing.factor(Smoothing.secondsSince(this.effect$lastNanos), Smoothing.TAU_COLOR);
        this.effect$lastNanos = System.nanoTime();
        if (!this.effect$skyColorInitialized) {
            this.effect$skyR = tr;
            this.effect$skyG = tg;
            this.effect$skyB = tb;
            this.effect$skyColorInitialized = true;
        } else {
            this.effect$skyR += (tr - this.effect$skyR) * blend;
            this.effect$skyG += (tg - this.effect$skyG) * blend;
            this.effect$skyB += (tb - this.effect$skyB) * blend;
        }
        return ARGB.color(
                ARGB.alpha(color),
                Math.round(this.effect$skyR),
                Math.round(this.effect$skyG),
                Math.round(this.effect$skyB)
        );
    }
}
