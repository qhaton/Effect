package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Ksyxis (MIT, VidTu/Ksyxis) — shrink the join-area preload: the ticket
 * radius in {@code PrepareSpawnTask$Preparing}'s chunk-load lambda drops
 * from 3 (7x7 = 49 chunks) to 1 (3x3 = 9 chunks), so joining preloads far
 * fewer chunks while the spawn area itself stays fully loaded.
 *
 * <p>Radius must stay &gt;= 1 and match the {@code waitForEntities} radius
 * patched in PrepareSpawnTaskReadyMixin: final 26.2 blocks the server thread
 * until entities are loaded in every chunk of that radius — with radius 0
 * the outer chunks never receive tickets and the join hangs forever on
 * "Preparing spawn area" (seen in the field, 2026-12-25).
 *
 * <p>Marked {@code require = 0}: if a future mapping renames the lambda the
 * game simply keeps vanilla behaviour instead of failing to apply.
 */
@Mixin(targets = "net.minecraft.server.network.config.PrepareSpawnTask$Preparing")
public class PrepareSpawnTaskPreparingMixin {

    @ModifyConstant(method = "lambda$tick$0", constant = @Constant(intValue = 3), require = 0)
    private int effect$skipJoinAreaRadius(int radius) {
        return EffectConfig.get().fastWorldJoin ? 1 : radius;
    }
}
