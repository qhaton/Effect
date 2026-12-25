package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import dev.effect.client.ClientSort;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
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
 * <p>{@code init()} also runs on every window resize (the renderable list is
 * cleared there first), so the button is re-created there and never
 * duplicated.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class InventorySortButtonMixin {

    @Inject(method = "init", at = @At("TAIL"))
    private void effect$addSortButton(CallbackInfo ci) {
        if (!EffectConfig.get().clientSort) {
            return;
        }
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (screen instanceof CreativeModeInventoryScreen) {
            return;
        }
        int width = ((ScreenAccessor) (Object) screen).effect$getWidth();
        Button button = Button.builder(Component.literal("Sort"), b ->
                ClientSort.sortOpenScreen(Minecraft.getInstance()))
                .pos(width - 134, 4)
                .size(130, 18)
                .build();
        ((ScreenAccessor) (Object) screen).effect$addRenderableWidget(button);
    }
}
