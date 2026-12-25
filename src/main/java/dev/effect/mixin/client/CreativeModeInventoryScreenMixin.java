package dev.effect.mixin.client;

import dev.effect.client.Smoothing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smooth scrolling for the creative inventory item grid. Vanilla jumps the
 * five visible rows instantly per wheel step; the wheel now only moves a
 * target and {@code extractRenderState} (every frame) eases
 * {@code scrollOffs} toward it, calling {@code menu.scrollTo} on the way —
 * the same easing the options list uses.
 *
 * <p>{@code scrollOffs} is declared in the target class so it can be
 * shadowed; {@code menu} is inherited from {@code AbstractContainerScreen}
 * and reached through {@link AbstractContainerScreenAccessor}.
 */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeModeInventoryScreenMixin {

    @Shadow
    private float scrollOffs;

    @Unique
    private float effect$targetScroll;

    @Unique
    private long effect$lastNanos;

    @WrapOperation(
            method = "mouseScrolled(DDDD)Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$ItemPickerMenu;subtractInputFromScroll(FD)F"
            )
    )
    private float effect$captureScrollTarget(
            CreativeModeInventoryScreen.ItemPickerMenu menu, float scrollOffs, double input, Operation<Float> original) {
        float target = original.call(menu, scrollOffs, input);
        this.effect$targetScroll = target;
        // Return the unchanged position so vanilla's following
        // menu.scrollTo(scrollOffs) re-applies the current value; the easing
        // below animates toward the captured target instead of jumping.
        return scrollOffs;
    }

    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
            at = @At("HEAD")
    )
    private void effect$easeScroll(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        double dt = Smoothing.secondsSince(this.effect$lastNanos);
        this.effect$lastNanos = System.nanoTime();
        float difference = this.effect$targetScroll - this.scrollOffs;
        if (Math.abs(difference) > 0.0015F) {
            this.scrollOffs = this.scrollOffs + difference * (float) Smoothing.factor(dt, Smoothing.TAU_UI);
            ((AbstractContainerScreenAccessor<CreativeModeInventoryScreen.ItemPickerMenu>) (Object) this)
                    .effect$getMenu()
                    .scrollTo(this.scrollOffs);
        }
    }

    @Inject(method = "selectTab(Lnet/minecraft/world/item/CreativeModeTab;)V", at = @At("TAIL"))
    private void effect$resetScrollTarget(CreativeModeTab tab, CallbackInfo ci) {
        this.effect$targetScroll = this.scrollOffs;
    }
}
