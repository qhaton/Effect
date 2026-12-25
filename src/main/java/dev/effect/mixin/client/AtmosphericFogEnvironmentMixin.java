package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fog distance control: vanilla 26.2 reads the overworld fog distances from
 * environment attributes (FOG_END_DISTANCE / SKY_FOG_END_DISTANCE). When the
 * attribute value is far beyond the view there is no visible fog wall at all.
 * {@code fogDistanceScale} (1.0 = vanilla, lower = fog closer) scales those
 * two distances; start distance stays vanilla so the band shape is kept.
 *
 * <p>{@code require = 0}: the redirect matches the erased generic
 * {@code getValue(EnvironmentAttribute, float)} call; if that shape ever
 * changes upstream the fog option self-disables instead of breaking the game.
 */
@Mixin(AtmosphericFogEnvironment.class)
public class AtmosphericFogEnvironmentMixin {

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
        if (scale >= 1.0F) {
            return value;
        }
        if (attribute == EnvironmentAttributes.FOG_END_DISTANCE
                || attribute == EnvironmentAttributes.SKY_FOG_END_DISTANCE) {
            return value * scale;
        }
        return value;
    }
}
