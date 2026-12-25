package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Removes the two grey separator lines (header/footer strips) around the
 * world list. Scoped to WorldSelectionList only — other vanilla lists keep
 * their separators, and EffectOptionsList overrides the method itself.
 */
@Mixin(AbstractSelectionList.class)
public class AbstractSelectionListMixin {

    @Inject(method = "extractListSeparators(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", at = @At("HEAD"), cancellable = true)
    private void effect$hideWorldListLines(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (EffectConfig.get().cleanWorldList && (Object) this instanceof WorldSelectionList) {
            ci.cancel();
        }
    }
}
