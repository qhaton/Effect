package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import dev.effect.EffectMod;
import net.minecraft.client.Minecraft;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;

/**
 * Fog distance control: vanilla 26.2 reads the overworld fog end from
 * environment attributes (FOG_END_DISTANCE / SKY_FOG_END_DISTANCE), which is
 * far beyond the view, so no fog is visible. The fog end is capped at
 * {@code fogDistanceScale} times the render distance in blocks. The default
 * puts the fog wall just inside the render edge, where chunks appear.
 *
 * <p>Because the fog ends at the render edge, clouds further out are not
 * hidden by it. The fog start stays vanilla.</p>
 *
 * <p>{@code require = 0}: if the redirect no longer matches, the fog option
 * self-disables. The first time it runs, an INFO line is logged, so a
 * missing hook can be seen in latest.log.</p>
 */
@Mixin(AtmosphericFogEnvironment.class)
public class AtmosphericFogEnvironmentMixin {

    @Unique
    private static boolean effect$loggedActive;

    @Redirect(
            method = "setupFog",
            require = 0,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/attribute/EnvironmentAttributeProbe;getValue(Lnet/minecraft/world/attribute/EnvironmentAttribute;F)Ljava/lang/Object;"
            )
    )
    @SuppressWarnings({"unchecked", "rawtypes"})
    private Object effect$fogDistanceScale(EnvironmentAttributeProbe probe, EnvironmentAttribute attribute, float partialTicks) {
        float value = probe.getValue((EnvironmentAttribute<Float>) attribute, partialTicks);
        float scale = EffectConfig.get().fogDistanceScale;
        if (!effect$loggedActive) {
            effect$loggedActive = true;
            EffectMod.LOGGER.info("[Effect] fog hook active (fogDistanceScale={})", scale);
        }
        if (scale >= 1.0F) {
            return value;
        }
        if (attribute == EnvironmentAttributes.FOG_END_DISTANCE
                || attribute == EnvironmentAttributes.SKY_FOG_END_DISTANCE) {
            float renderBlocks = Minecraft.getInstance().options.renderDistance().get() * 16.0F;
            return Math.min(value, renderBlocks * scale);
        }
        return value;
    }
}
