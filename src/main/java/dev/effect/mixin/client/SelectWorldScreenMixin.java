package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Clean world list: hides the search box (and stops it from grabbing the
 * initial keyboard focus). The list itself stays fully functional.
 */
@Mixin(SelectWorldScreen.class)
public class SelectWorldScreenMixin {

    @Shadow
    protected EditBox searchBox;

    @Inject(method = "init", at = @At("TAIL"))
    private void effect$hideSearchBox(CallbackInfo ci) {
        if (EffectConfig.get().cleanWorldList && this.searchBox != null) {
            this.searchBox.setVisible(false);
        }
    }

    /** vanilla calls setInitialFocus() after init; skip it so typing goes to hotkeys, not the hidden box. */
    @Inject(method = "setInitialFocus()V", at = @At("HEAD"), cancellable = true)
    private void effect$noSearchFocus(CallbackInfo ci) {
        if (EffectConfig.get().cleanWorldList) {
            ci.cancel();
        }
    }
}
