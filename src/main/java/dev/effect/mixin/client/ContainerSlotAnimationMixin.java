package dev.effect.mixin.client;

import dev.effect.client.ClientSortAnimator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the client-side sort animation (see {@link ClientSortAnimator}):
 * while it runs, the region slots are skipped so the sliding stacks can be
 * drawn in their place, inside the same pose context.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerSlotAnimationMixin {

    @Inject(method = "extractSlot", at = @At("HEAD"), cancellable = true)
    private void effect$skipAnimatedSlot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (ClientSortAnimator.activeFor(screen) && ClientSortAnimator.isInRegion(slot.index)) {
            ci.cancel();
        }
    }

    @Inject(method = "extractSlots", at = @At("TAIL"))
    private void effect$drawAnimatedSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        ClientSortAnimator.drawIfActive(screen, graphics);
    }
}
