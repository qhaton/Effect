package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Blur behind ALL GUIs: in-game UIs (inventories, containers, chat) take the
 * transparent-background branch of {@code Screen.extractBackground} and never
 * blurred. When {@code blurAllGuis} is on, the blur pass runs first and the
 * vanilla dim overlay follows, so the world behind stays visible but soft.
 * Title/pause/options screens already blur through the other branch.
 */
@Mixin(Screen.class)
public abstract class ScreenMixin {

    @Shadow
    protected abstract void extractBlurredBackground(GuiGraphicsExtractor graphics);

    @Shadow
    public abstract void extractTransparentBackground(GuiGraphicsExtractor graphics);

    @Shadow
    protected abstract void extractMenuBackground(GuiGraphicsExtractor graphics);

    @Redirect(method = "extractBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;extractTransparentBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private void effect$blurInGameUi(Screen self, GuiGraphicsExtractor graphics) {
        if (EffectConfig.get().blurAllGuis) {
            this.extractBlurredBackground(graphics);
        }
        this.extractTransparentBackground(graphics);
    }

    /**
     * Menu screens (world list, options, ...) draw a dark overlay texture on
     * top of the blurred panorama. With {@code cleanMenuBackground} the
     * panorama keeps its blur but loses the dimming; list rows and text keep
     * their own backgrounds, so readability is unchanged.
     */
    @Redirect(method = "extractBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private void effect$noMenuDim(Screen self, GuiGraphicsExtractor graphics) {
        if (!EffectConfig.get().cleanMenuBackground) {
            this.extractMenuBackground(graphics);
        }
    }
}
