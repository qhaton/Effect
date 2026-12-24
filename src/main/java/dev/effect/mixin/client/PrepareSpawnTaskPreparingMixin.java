package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Ksyxis (MIT, VidTu/Ksyxis) — skip the 7x7 join-area preload: the ticket
 * radius in {@code PrepareSpawnTask$Preparing}'s chunk-load lambda drops from
 * 3 to 0, so joining no longer blocks on loading that ring of spawn chunks.
 * Marked {@code require = 0}: if a future mapping renames the lambda the
 * game simply keeps vanilla behaviour instead of failing to apply.
 */
@Mixin(targets = "net.minecraft.server.network.config.PrepareSpawnTask$Preparing")
public class PrepareSpawnTaskPreparingMixin {

    @ModifyConstant(method = "lambda$tick$0", constant = @Constant(intValue = 3), require = 0)
    private int effect$skipJoinAreaRadius(int radius) {
        return EffectConfig.get().fastWorldJoin ? 0 : radius;
    }
}
