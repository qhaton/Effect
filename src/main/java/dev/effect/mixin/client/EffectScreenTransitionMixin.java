package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Screen transitions: every screen open (and every screen at game start /
 * join flow) fades in with a quick black shutter instead of popping in.
 * The fade is tracked on the {@link Gui} instance and drawn as a fullscreen
 * fill on top of the freshly-drawn screen — tooltips, subtitles and deferred
 * elements ride along. The effect is config-gated (screenTransitions) and
 * cheap (one fullscreen fill every frame for ~0.22 s).
 */
@Mixin(Gui.class)
public class EffectScreenTransitionMixin {

    @Unique
    private long effect$fadeStartMs;

    @Unique
    private static final long EFFECT_FADE_MS = 220L;

    @Inject(method = "setScreen", at = @At("TAIL"))
    private void effect$startFade(CallbackInfo ci) {
        Gui self = (Gui) (Object) this;
        if (self.screen() != null) {
            effect$fadeStartMs = Util.getMillis();
        }
    }

    @Redirect(
            method = "extractRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderStateWithTooltipAndSubtitles(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"
            )
    )
    private void effect$fadeShutter(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        screen.extractRenderStateWithTooltipAndSubtitles(graphics, mouseX, mouseY, a);
        if (!EffectConfig.get().screenTransitions) {
            return;
        }
        long now = Util.getMillis();
        long age = now - effect$fadeStartMs;
        if (effect$fadeStartMs == 0L || age >= EFFECT_FADE_MS || age < 0L) {
            return;
        }
        double progress = age / (double) EFFECT_FADE_MS;
        int alpha = (int) ((1.0 - progress) * 235.0);
        if (alpha <= 0) {
            return;
        }
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (alpha << 24) | 0x000000);
    }
}
