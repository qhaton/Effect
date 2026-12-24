package dev.effect.mixin.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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
 */
@Mixin(AbstractButton.class)
public abstract class AbstractButtonMixin {

    @Shadow
    public abstract boolean isActive();

    @Shadow
    public abstract boolean isHoveredOrFocused();

    @Shadow
    public abstract int getX();

    @Shadow
    public abstract int getY();

    @Shadow
    public abstract int getWidth();

    @Shadow
    public abstract int getHeight();

    @Unique
    private float effect$hoverProgress;

    @Inject(method = "extractWidgetRenderState", at = @At("TAIL"))
    private void effect$hoverUnderline(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        boolean hovered = this.isActive() && this.isHoveredOrFocused();
        float target = hovered ? 1.0F : 0.0F;
        this.effect$hoverProgress += (target - this.effect$hoverProgress) * 0.3F;
        if (this.effect$hoverProgress < 0.02F) {
            this.effect$hoverProgress = 0.0F;
            return;
        }
        int full = this.getWidth() - 6;
        int width = (int) ((float) full * this.effect$hoverProgress);
        if (width <= 0) {
            return;
        }
        int left = this.getX() + 3 + (full - width) / 2;
        int top = this.getY() + this.getHeight();
        graphics.fill(left, top, left + width, top + 1, 0xFFFFFFFF);
    }
}
