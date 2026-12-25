package dev.effect.mixin.client;

import dev.effect.client.Smoothing;
import dev.effect.client.EffectOptionsList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smooth UI scrolling: mouse-wheel scroll sets a target instead of jumping,
 * and the visible scroll position eases toward it every frame (option lists,
 * video settings, chat-like areas — everything built on AbstractScrollArea).
 * Scrollbar dragging, Home/End keys and resizes still apply directly; the
 * eases adopt any external change on the next frame so nothing fights.
 */
@Mixin(AbstractScrollArea.class)
public abstract class AbstractScrollAreaMixin {

    @Shadow
    public abstract double scrollAmount();

    @Shadow
    public abstract void setScrollAmount(double scrollAmount);

    @Shadow
    public abstract int maxScrollAmount();

    @Unique
    private double effect$targetScroll;

    @Unique
    private double effect$lastAppliedScroll;

    @Unique
    private boolean effect$hasSmoothTarget;

    @Unique
    private long effect$lastNanos;

    @Redirect(method = "mouseScrolled", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/AbstractScrollArea;setScrollAmount(D)V"))
    private void effect$smoothWheelTarget(AbstractScrollArea area, double newAmount) {
        // Vanilla computed newAmount from the visible position, which lags behind
        // while an ease is running. Apply only the wheel delta to the target, so
        // quick spins accumulate instead of overwriting each other.
        double delta = newAmount - area.scrollAmount();
        if (area instanceof EffectOptionsList) {
            ((EffectOptionsList) area).nudgeTarget(delta);
            return;
        }
        double base = this.effect$hasSmoothTarget ? this.effect$targetScroll : area.scrollAmount();
        this.effect$targetScroll = Mth.clamp(base + delta, 0.0, (double) this.maxScrollAmount());
        this.effect$hasSmoothTarget = true;
    }

    @Inject(method = "extractScrollbar", at = @At("HEAD"))
    private void effect$easeScroll(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        double dt = Smoothing.secondsSince(this.effect$lastNanos);
        this.effect$lastNanos = System.nanoTime();
        if (!this.effect$hasSmoothTarget) {
            this.effect$lastAppliedScroll = this.scrollAmount();
            return;
        }
        if (this.scrollAmount() != this.effect$lastAppliedScroll) {
            // Someone else moved the scroll (drag, resize, key): adopt it.
            this.effect$targetScroll = this.scrollAmount();
        }
        double diff = this.effect$targetScroll - this.scrollAmount();
        if (Math.abs(diff) < 0.5) {
            this.setScrollAmount(this.effect$targetScroll);
            this.effect$lastAppliedScroll = this.scrollAmount();
            this.effect$hasSmoothTarget = false;
            return;
        }
        this.setScrollAmount(this.scrollAmount() + diff * Smoothing.factor(dt, Smoothing.TAU_UI));
        this.effect$lastAppliedScroll = this.scrollAmount();
    }
}
