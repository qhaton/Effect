package dev.effect.mixin.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Hides rarely used pause-menu buttons — advancements, statistics, send
 * feedback, report bugs, friends and player reporting — so the menu is
 * shorter and cleaner.
 *
 * <p>The buttons are placed through {@code RowHelper.addChild(T)}, which is
 * also used by options/share-to-LAN, so the redirect matches the six
 * translation keys and passes every other widget through unchanged. Skipping
 * the add keeps the grid indices consistent and the layout simply reflows.
 */
@Mixin(PauseScreen.class)
public class PauseScreenMixin {

    @Redirect(
            method = "createPauseMenu",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;"
            )
    )
    private LayoutElement effect$skipPauseButtons(GridLayout.RowHelper helper, LayoutElement child) {
        if (child instanceof Button button && isRemoved(button.getMessage())) {
            return child;
        }
        return helper.addChild(child);
    }

    /**
     * 26.2 builds the report-bugs / send-feedback row as icon buttons added
     * through a horizontal {@link LinearLayout} inside
     * {@code createPauseMenu} — same keys, different list widget.
     */
    @Redirect(
            method = "createPauseMenu",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/layouts/LinearLayout;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;"
            )
    )
    private LayoutElement effect$skipPauseIconButtons(LinearLayout helper, LayoutElement child) {
        if (child instanceof Button button && isRemoved(button.getMessage())) {
            return child;
        }
        return helper.addChild(child);
    }

    private static boolean isRemoved(Component message) {
        if (!(message.getContents() instanceof TranslatableContents contents)) {
            return false;
        }
        String key = contents.getKey();
        return key.equals("gui.advancements")
                || key.equals("gui.stats")
                || key.equals("menu.sendFeedback")
                || key.equals("menu.reportBugs")
                || key.equals("gui.friends.open")
                || key.equals("menu.playerReporting");
    }
}
