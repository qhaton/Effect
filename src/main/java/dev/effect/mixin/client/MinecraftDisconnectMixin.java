package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import dev.effect.client.BackgroundSaves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * FastQuit (MIT, contariaa/FastQuit): returning to the menu no longer waits
 * for the single-player server to finish saving. {@code disconnect} already
 * calls {@code server.halt(false)} before checking {@code isShutdown()} —
 * the redirect pretends the server is down, so the blocking
 * {@code while (!isShutdown()) renderFrame()} loop is skipped and the save
 * continues on the server thread at background priority.
 *
 * <p>Safety net: {@code exitWorldAndClose} and {@code crash} join every
 * registered save before the JVM exits, so quitting the game never cuts a
 * save in half. Reopening a world while it is still saving waits first
 * (WorldOpenFlowsMixin).
 */
@Mixin(Minecraft.class)
public abstract class MinecraftDisconnectMixin {

    @Redirect(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/server/IntegratedServer;isShutdown()Z"))
    private boolean effect$backgroundSave(IntegratedServer server) {
        boolean shutdown = server.isShutdown();
        if (!shutdown && EffectConfig.get().fastQuit) {
            BackgroundSaves.register(server);
            return true;
        }
        return shutdown;
    }

    @Inject(method = "exitWorldAndClose", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;disconnectWithProgressScreen()V", shift = At.Shift.AFTER))
    private void effect$waitForBackgroundSavesOnExit(CallbackInfo ci) {
        if (EffectConfig.get().fastQuit) {
            BackgroundSaves.joinAll();
        }
    }

    @Inject(method = "crash", at = @At("HEAD"))
    private static void effect$waitForBackgroundSavesOnCrash(CallbackInfo ci) {
        BackgroundSaves.joinAll();
    }
}
