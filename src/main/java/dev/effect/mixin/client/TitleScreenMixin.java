package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CommonButtons;
import net.minecraft.client.gui.components.FriendsButton;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;

/**
 * Clean title screen: no version/branding line at the bottom left, no
 * copyright line, no Minecraft Realms button, no Realms notification
 * overlay, and the language/accessibility/friends icon row moved from
 * mid-screen to the bottom centre. Everything is gated by
 * {@code cleanTitleScreen}.
 *
 * <p>Widget add/remove goes through {@link ScreenAccessor} because the
 * helpers are declared on {@link Screen} — a {@code @Shadow} in this
 * subclass mixin cannot resolve there and would silently disable the whole
 * mixin (this was the "title screen not changing" bug). Only the
 * {@code friends} field is shadowed, which TitleScreen declares itself.
 *
 * <p>The bottom lines are drawn by GuiGraphicsExtractor.text overloads in
 * TitleScreen.extractRenderState. The official 26.2 drawing path may use
 * either the String or the Component/FormattedCharSequence overload (the
 * reference dump we had was a modified fork here), so all three overloads
 * are redirected; each has {@code require = 0} so a missing overload is a
 * silent no-op instead of a broken launch.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {

    /** Declared in TitleScreen itself (Screen has no such field). */
    @Shadow
    private FriendsButton friends;

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void effect$cleanTitle(CallbackInfo ci) {
        if (!EffectConfig.get().cleanTitleScreen) {
            return;
        }
        Screen self = (Screen) (Object) this;
        ScreenAccessor accessor = (ScreenAccessor) self;
        for (GuiEventListener listener : new ArrayList<>(self.children())) {
            if (!(listener instanceof AbstractWidget widget)) {
                continue;
            }
            boolean remove = widget instanceof PlainTextButton
                    || widget instanceof FriendsButton
                    || (widget instanceof SpriteIconButton && effect$isKey(widget, "options.language", "options.accessibility"))
                    || effect$isKey(widget, "menu.online");
            if (remove) {
                accessor.effect$removeWidget(widget);
            }
        }

        // Move Options/Quit into the freed Realms/Online row (directly under
        // Multiplayer): vanilla anchors them to the very bottom, where they
        // collided with the relocated icon row. The row position is derived
        // from the multiplayer button's actual Y so it adapts to forks.
        int rowY = -1;
        for (GuiEventListener listener : self.children()) {
            if (listener instanceof AbstractWidget widget && effect$isKey(widget, "menu.multiplayer")) {
                rowY = widget.getY() + 24;
                break;
            }
        }
        if (rowY >= 0) {
            for (GuiEventListener listener : new ArrayList<>(self.children())) {
                if (!(listener instanceof AbstractWidget widget)) {
                    continue;
                }
                if (effect$isKey(widget, "menu.options")) {
                    widget.setPosition(self.width / 2 - 100, rowY);
                } else if (effect$isKey(widget, "menu.quit")) {
                    widget.setPosition(self.width / 2 + 2, rowY);
                }
            }
        }

        // Icon row, bottom centre: 3 icons of 20px with 4px gaps.
        int y = self.height - 28;
        int x = self.width / 2 - 34;
        this.friends = accessor.effect$addRenderableWidget(CommonButtons.friends(20,
                pressed -> OnlineOptionsScreen.confirmFriendsListEnabled(
                        Minecraft.getInstance(),
                        () -> Minecraft.getInstance().gui.setScreen(new FriendsOverlayScreen(self)),
                        self),
                !Minecraft.getInstance().isDemo()));
        this.friends.setPosition(x, y);
        SpriteIconButton language = accessor.effect$addRenderableWidget(CommonButtons.language(20,
                pressed -> Minecraft.getInstance().gui.setScreen(
                        new LanguageSelectScreen(self, Minecraft.getInstance().options, Minecraft.getInstance().getLanguageManager())),
                true));
        language.setPosition(x + 24, y);
        SpriteIconButton accessibility = accessor.effect$addRenderableWidget(CommonButtons.accessibility(20,
                pressed -> Minecraft.getInstance().gui.setScreen(
                        new AccessibilityOptionsScreen(self, Minecraft.getInstance().options)),
                true));
        accessibility.setPosition(x + 48, y);
    }

    @Redirect(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"),
            require = 0)
    private void effect$noVersionLine(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        if (!EffectConfig.get().cleanTitleScreen) {
            graphics.text(font, text, x, y, color);
        }
    }

    @Redirect(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"),
            require = 0)
    private void effect$noCopyrightLine(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
        if (!EffectConfig.get().cleanTitleScreen) {
            graphics.text(font, text, x, y, color);
        }
    }

    @Redirect(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)V"),
            require = 0)
    private void effect$noCopyrightLineSeq(GuiGraphicsExtractor graphics, Font font, FormattedCharSequence text, int x, int y, int color) {
        if (!EffectConfig.get().cleanTitleScreen) {
            graphics.text(font, text, x, y, color);
        }
    }

    /** Disables the Realms notification overlay (tick/extract/init are all gated on this). */
    @Inject(method = "realmsNotificationsEnabled()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void effect$noRealmsNotifications(CallbackInfoReturnable<Boolean> cir) {
        if (EffectConfig.get().cleanTitleScreen) {
            cir.setReturnValue(false);
        }
    }

    private static boolean effect$isKey(AbstractWidget widget, String... keys) {
        if (widget.getMessage().getContents() instanceof TranslatableContents contents) {
            for (String key : keys) {
                if (contents.getKey().equals(key)) {
                    return true;
                }
            }
        }
        return false;
    }
}
