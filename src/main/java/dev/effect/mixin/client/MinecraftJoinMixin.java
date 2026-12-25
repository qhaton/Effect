package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Ksyxis (MIT, VidTu/Ksyxis): new worlds get a fake minimum loading delay
 * ({@code LevelLoadTracker(500L)} inside {@code doWorldLoad}). Zeroing the
 * constant removes the artificial half-second wait — the tracker itself and
 * the loading screen keep working with a 0 ms minimum.
 */
@Mixin(Minecraft.class)
public class MinecraftJoinMixin {

    @ModifyConstant(method = "doWorldLoad(Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;Lnet/minecraft/server/packs/repository/PackRepository;Lnet/minecraft/server/WorldStem;Ljava/util/Optional;Z)V",
            constant = @Constant(longValue = 500L), require = 0)
    private long effect$noFakeWorldLoadDelay(long delay) {
        return EffectConfig.get().fastWorldJoin ? 0L : delay;
    }
}
