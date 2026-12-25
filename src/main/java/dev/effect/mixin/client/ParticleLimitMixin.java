package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.Queue;

/**
 * Applies a global budget to client particles without touching server logic.
 *
 * <p>The budget includes both active groups and the pending-add queue. The
 * createParticle hook rejects work before a provider allocates a particle;
 * the add hook also covers callers that construct a particle themselves.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleLimitMixin {

    @Shadow
    @Final
    private Map<ParticleRenderType, ParticleGroup<?>> particles;

    @Shadow
    @Final
    private Queue<Particle> particlesToAdd;

    @Inject(
            method = "createParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void effect$rejectParticleCreation(
            ParticleOptions options,
            double x, double y, double z,
            double xa, double ya, double za,
            CallbackInfoReturnable<Particle> cir
    ) {
        if (effect$atParticleLimit()) {
            cir.setReturnValue(null);
        }
    }

    @Inject(
            method = "add(Lnet/minecraft/client/particle/Particle;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void effect$rejectParticleAdd(Particle particle, CallbackInfo ci) {
        if (effect$atParticleLimit()) {
            ci.cancel();
        }
    }

    @Unique
    private boolean effect$atParticleLimit() {
        EffectConfig cfg = EffectConfig.get();
        if (!cfg.enableParticleLimit) {
            return false;
        }

        long count = this.particlesToAdd.size();
        for (ParticleGroup<?> group : this.particles.values()) {
            count += group.size();
        }
        return count >= cfg.effectiveMaxParticles();
    }
}
