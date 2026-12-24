package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.concurrent.CompletableFuture;

/**
 * Fast language switch: instead of a full resource-pack reload (textures,
 * models, shaders — seconds of freeze), rerun only the LanguageManager
 * reload listener. It rebuilds the language stack, swaps {@code I18n} and
 * {@code Language}, and fires the callback that refreshes search trees —
 * everything a language change actually needs. Fonts and GUI text resolve
 * translations per frame, so they pick the new language up immediately.
 */
@Mixin(LanguageSelectScreen.class)
public class LanguageSelectScreenMixin {

    @Redirect(method = "onDone", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;reloadResourcePackss()Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Void> effect$fastLanguageSwitch(Minecraft minecraft) {
        if (!EffectConfig.get().fastLanguageSwitch) {
            return minecraft.reloadResourcePackss();
        }
        minecraft.getLanguageManager().onResourceManagerReload(minecraft.getResourceManager());
        return CompletableFuture.completedFuture(null);
    }
}
