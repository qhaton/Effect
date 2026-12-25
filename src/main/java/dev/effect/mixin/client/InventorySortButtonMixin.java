package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import dev.effect.client.ClientSort;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a "Sort" button to every container screen (player inventory, chests,
 * shulkers, anvils, ...), in the top-right corner. Clicking it runs the same
 * client-side sorting as the R hotkey (PICKUP clicks, so vanilla servers
 * accept it). Creative mode and "sort disabled" are skipped: the button is
 * not added, not hidden.
 *
 * <p>Injected at the tail of both {@link Screen#init(int,int)} (every screen
 * goes through it) and {@link Screen#rebuildWidgets()} (clears the renderable
 * list on resize). Idempotent: an existing live button is reused, a stale one
 * is rebuilt.
 */
@Mixin(Screen.class)
public abstract class InventorySortButtonMixin {

    @Unique
    private Button effect$sortButtonInstance;

    @Inject(method = "init(int,int)V", at = @At("TAIL"))
    private void effect$initSortButton(CallbackInfo ci) {
        effect$ensureSortButton((Screen) (Object) this);
    }

    @Inject(method = "rebuildWidgets", at = @At("TAIL"))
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
        int width = ((ScreenAccessor) (Object) screen).effect$getWidth();
        Button button = Button.builder(Component.literal("Sort"), b ->
                ClientSort.sortOpenScreen(Minecraft.getInstance()))
                .pos(width - 134, 4)
                .size(130, 18)
                .build();
        ((ScreenAccessor) (Object) screen).effect$addRenderableWidget(button);
        effect$sortButtonInstance = button;
    }

    private boolean effect$contains(AbstractContainerScreen<?> screen, Button button) {
        for (GuiEventListener child : screen.children()) {
            if (child == button) {
                return true;
            }
        }
        return false;
    }
}
