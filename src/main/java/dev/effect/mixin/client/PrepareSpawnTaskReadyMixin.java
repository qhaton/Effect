package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Ksyxis (MIT, VidTu/Ksyxis) — companions of the join-area shrink in
 * PrepareSpawnTaskPreparingMixin, same radius (1):
 * <ul>
 *   <li>{@code Ready.keepAlive} keeps re-adding the spawn ticket during the
 *       join handshake — now for the same 3x3 ring;</li>
 *   <li>{@code Ready.spawn} calls
 *       {@code spawnLevel.waitForEntities(spawnChunk, 3)}, which blocks the
 *       server thread until entities are loaded in every chunk of the given
 *       radius. With the preload radius lowered to 1 that wait would never
 *       finish for the untouched outer ring — it is lowered to 1 as well, so
 *       the wait covers exactly the chunks that actually got tickets.</li>
 * </ul>
 * {@code require = 0} keeps a future rename from breaking the load.
 */
@Mixin(targets = "net.minecraft.server.network.config.PrepareSpawnTask$Ready")
public class PrepareSpawnTaskReadyMixin {

    @ModifyConstant(method = "keepAlive", constant = @Constant(intValue = 3), require = 0)
    private int effect$skipJoinKeepAliveRadius(int radius) {
        return EffectConfig.get().fastWorldJoin ? 1 : radius;
    }

    @ModifyConstant(method = "spawn", constant = @Constant(intValue = 3), require = 0)
    private int effect$skipJoinEntityWaitRadius(int radius) {
        return EffectConfig.get().fastWorldJoin ? 1 : radius;
    }
}
