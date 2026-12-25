package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * One look for every menu: when {@code cleanMenuChrome} is on (default), the
 * two thin separator lines (header/footer strips) around every list are
 * removed and the menu-list background overlay is made transparent — the
 * blurred world shows through instead, in line with Effect's own lists.
 * Other vanilla screens (pause, world list, ...) get the same language.
 * Effect's own EffectOptionsList keeps its own equivalent overrides (it
 * extends this class, but overriding the methods means this inject never
 * runs for it).
 */
@Mixin(AbstractSelectionList.class)
public abstract class AbstractSelectionListMixin {

    @Inject(method = "extractListSeparators", at = @At("HEAD"), cancellable = true)
    private void effect$hideSeparatorLines(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (EffectConfig.get().cleanMenuChrome) {
            ci.cancel();
        }
    }

    @Inject(method = "extractListBackground", at = @At("HEAD"), cancellable = true)
    private void effect$hideListBackground(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (EffectConfig.get().cleanMenuChrome) {
            ci.cancel();
        }
    }
}
