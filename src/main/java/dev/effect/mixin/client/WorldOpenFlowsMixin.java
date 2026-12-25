package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import dev.effect.client.BackgroundSaves;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Companion of the background save: if the player reopens a world while its save is still
 * running in the background, wait for that save first — with the same
 * "Saving world" screen and frame loop vanilla {@code disconnect} uses —
 * instead of letting the world-open flow trip over the locked session.
 */
@Mixin(WorldOpenFlows.class)
public class WorldOpenFlowsMixin {

    @Inject(method = "openWorld", at = @At("HEAD"))
    private void effect$waitForBackgroundSave(String levelId, Runnable onCancel, CallbackInfo ci) {
        if (!EffectConfig.get().fastQuit || !BackgroundSaves.anySaving()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new GenericMessageScreen(Gui.SAVING_LEVEL));
        BackgroundSaves.waitForAllRendering(minecraft);
    }
}
