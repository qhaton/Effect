package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import dev.effect.client.SortButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a Client Sort-style icon button to every container screen (player
 * inventory, chests, shulkers, anvils, ...), right of the container's edge.
 * Clicking it runs the same client-side sorting as the R hotkey (PICKUP
 * clicks, so vanilla servers accept it). Creative mode and "sort disabled"
 * are skipped: the button is not added, not hidden.
 *
 * <p>Idempotent: an existing live button is reused, a stale one is rebuilt.
 */
@Mixin(Screen.class)
public abstract class InventorySortButtonMixin {

    @Unique
    private SortButton effect$sortButtonInstance;

    @Inject(method = "init(II)V", at = @At("TAIL"))
    private void effect$initSortButton(CallbackInfo ci) {
        effect$ensureSortButton((Screen) (Object) this);
    }

    @Inject(method = "rebuildWidgets()V", at = @At("TAIL"))
    private void effect$rebuildSortButton(CallbackInfo ci) {
        effect$ensureSortButton((Screen) (Object) this);
    }

    private void effect$ensureSortButton(Screen self) {
        if (!EffectConfig.get().clientSort) {
            return;
        }
        if (!(self instanceof AbstractContainerScreen<?> screen)) {
            return;
        }
        if (screen instanceof CreativeModeInventoryScreen) {
            return;
        }
        if (effect$sortButtonInstance != null && effect$contains(screen, effect$sortButtonInstance)) {
            return;
        }
        effect$sortButtonInstance = null;
        SortButton button = new SortButton(self, screen);
        ((ScreenAccessor) (Object) screen).effect$addRenderableWidget(button);
        effect$sortButtonInstance = button;
    }

    private boolean effect$contains(AbstractContainerScreen<?> screen, SortButton button) {
        for (GuiEventListener child : screen.children()) {
            if (child == button) {
                return true;
            }
        }
        return false;
    }
}
