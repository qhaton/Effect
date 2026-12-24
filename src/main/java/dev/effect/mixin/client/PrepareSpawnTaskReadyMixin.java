package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Ksyxis (MIT, VidTu/Ksyxis) — companion to the join-area skip: the
 * {@code Ready.keepAlive} ticket that kept re-adding the 7x7 spawn ring
 * during the join handshake is zeroed as well. {@code require = 0} keeps a
 * future rename from breaking the load.
 */
@Mixin(targets = "net.minecraft.server.network.config.PrepareSpawnTask$Ready")
public class PrepareSpawnTaskReadyMixin {

    @ModifyConstant(method = "keepAlive", constant = @Constant(intValue = 3), require = 0)
    private int effect$skipJoinKeepAliveRadius(int radius) {
        return EffectConfig.get().fastWorldJoin ? 0 : radius;
    }
}
