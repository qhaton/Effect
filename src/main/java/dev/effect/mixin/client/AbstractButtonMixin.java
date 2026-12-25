package dev.effect.mixin.client;

import dev.effect.client.Smoothing;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smooth hover feedback for every button: an underline grows from the centre
 * while the pointer (or keyboard focus) is on the button and shrinks back
 * when it leaves — the first step of the "smooth UI animations" pass. Drawn
 * after the vanilla widget so it always sits on top; inactive buttons are
 * skipped.
 *
 * <p>Final 26.2: {@code isActive}, {@code isHoveredOrFocused} and the
 * geometry getters are declared on {@link AbstractWidget}, not on
 * {@link AbstractButton} — @Shadow only resolves members of the target class
 * itself, so these are accessed through a widening cast instead.
 */
@Mixin(AbstractButton.class)
public abstract class AbstractButtonMixin {

    @Unique
    private float effect$hoverProgress;

    @Unique
    private long effect$lastNanos;

    @Inject(method = "extractWidgetRenderState", at = @At("TAIL"))
    private void effect$hoverUnderline(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        AbstractWidget self = (AbstractWidget) (Object) this;
        boolean hovered = self.isActive() && self.isHoveredOrFocused();
        float target = hovered ? 1.0F : 0.0F;
        float blend = Smoothing.factor(Smoothing.secondsSince(this.effect$lastNanos), Smoothing.TAU_UI);
        this.effect$lastNanos = System.nanoTime();
        this.effect$hoverProgress += (target - this.effect$hoverProgress) * blend;
        if (this.effect$hoverProgress < 0.02F) {
            this.effect$hoverProgress = 0.0F;
            return;
        }
        int full = self.getWidth() - 6;
        int width = (int) ((float) full * this.effect$hoverProgress);
        if (width <= 0) {
            return;
        }
        int left = self.getX() + 3 + (full - width) / 2;
        int top = self.getY() + self.getHeight();
        graphics.fill(left, top, left + width, top + 1, 0xFFFFFFFF);
    }
}
