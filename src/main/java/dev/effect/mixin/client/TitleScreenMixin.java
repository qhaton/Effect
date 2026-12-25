package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CommonButtons;
import net.minecraft.client.gui.components.FriendsButton;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.internal.BrandingControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.function.ObjIntConsumer;

/**
 * Clean title screen: no version/branding lines at the bottom, no copyright
 * line, no Minecraft Realms button, no Realms notification overlay, and the
 * language/accessibility/friends icon row moved from mid-screen to the
 * bottom centre. Everything is gated by {@code cleanTitleScreen}.
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {

    @Shadow
    private FriendsButton friends;

    @Shadow
    protected abstract <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget);

    @Shadow
    protected abstract void removeWidget(GuiEventListener widget);

    @Inject(method = "init", at = @At("TAIL"))
    private void effect$cleanTitle(CallbackInfo ci) {
        if (!EffectConfig.get().cleanTitleScreen) {
            return;
        }
        TitleScreen self = (TitleScreen) (Object) this;
        for (GuiEventListener listener : new ArrayList<>(self.children())) {
            if (!(listener instanceof AbstractWidget widget)) {
                continue;
            }
            boolean remove = widget instanceof PlainTextButton
                    || widget instanceof FriendsButton
                    || (widget instanceof SpriteIconButton && effect$isKey(widget, "options.language", "options.accessibility"))
                    || effect$isKey(widget, "menu.online");
            if (remove) {
                this.removeWidget(widget);
            }
        }

        // Icon row, bottom centre: 3 icons of 20px with 4px gaps.
        int y = self.height - 28;
        int x = self.width / 2 - 34;
        this.friends = this.addRenderableWidget(CommonButtons.friends(20,
                pressed -> OnlineOptionsScreen.confirmFriendsListEnabled(
                        Minecraft.getInstance(),
                        () -> Minecraft.getInstance().gui.setScreen(new FriendsOverlayScreen(self)),
                        self),
                !Minecraft.getInstance().isDemo()));
        this.friends.setPosition(x, y);
        SpriteIconButton language = this.addRenderableWidget(CommonButtons.language(20,
                pressed -> Minecraft.getInstance().gui.setScreen(
                        new LanguageSelectScreen(self, Minecraft.getInstance().options, Minecraft.getInstance().getLanguageManager())),
                true));
        language.setPosition(x + 24, y);
        SpriteIconButton accessibility = this.addRenderableWidget(CommonButtons.accessibility(20,
                pressed -> Minecraft.getInstance().gui.setScreen(
                        new AccessibilityOptionsScreen(self, Minecraft.getInstance().options)),
                true));
        accessibility.setPosition(x + 48, y);
    }

    /** The version/branding lines at the bottom left ("Minecraft 26.2 (модифицировано)"). */
    @Redirect(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/internal/BrandingControl;forEachLine(ZZLjava/util/function/ObjIntConsumer;)V"))
    private void effect$noVersionLines(boolean includeMc, boolean reverse, ObjIntConsumer<String> consumer) {
        if (!EffectConfig.get().cleanTitleScreen) {
            BrandingControl.forEachLine(includeMc, reverse, consumer);
        }
    }

    /** The "© Mojang AB" line at the bottom right. */
    @Redirect(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/internal/BrandingControl;forEachAboveCopyrightLine(Ljava/util/function/ObjIntConsumer;)V"))
    private void effect$noCopyrightLines(ObjIntConsumer<String> consumer) {
        if (!EffectConfig.get().cleanTitleScreen) {
            BrandingControl.forEachAboveCopyrightLine(consumer);
        }
    }

    /** Disables the Realms notification overlay (tick/extract/init are all gated on this). */
    @Inject(method = "realmsNotificationsEnabled()Z", at = @At("HEAD"), cancellable = true)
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
