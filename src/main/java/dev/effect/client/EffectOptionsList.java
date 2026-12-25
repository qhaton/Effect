package dev.effect.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;

/** OptionsList with a dark background and frame-rate-independent smooth scrolling. */
public final class EffectOptionsList extends OptionsList {
    private double targetScroll;

    public EffectOptionsList(Minecraft minecraft, int width, OptionsSubScreen screen) {
        super(minecraft, width, screen);
    }

    public void clearForTab() {
        this.setFocused(null);
        this.clearEntries();
        this.targetScroll = 0.0;
        super.setScrollAmount(0.0);
    }

    @Override
    public void setScrollAmount(double scrollAmount) {
        // AbstractScrollArea calls this for wheel, scrollbar and keyboard
        // navigation. Keep the requested position and animate the visible one.
        this.targetScroll = Math.max(0.0, Math.min(scrollAmount, this.maxScrollAmount()));
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        double current = this.scrollAmount();
        double difference = this.targetScroll - current;
        if (Math.abs(difference) < 0.05) {
            if (current != this.targetScroll) {
                super.setScrollAmount(this.targetScroll);
            }
        } else {
            super.setScrollAmount(current + difference * 0.35);
        }
        super.extractWidgetRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    protected void extractListBackground(GuiGraphicsExtractor graphics) {
        // Light tint only: the blurred world behind the screen must stay
        // visible (the old 91%-opaque fill looked like a black menu).
        graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), 0x50101418);
    }

    @Override
    protected void extractListSeparators(GuiGraphicsExtractor graphics) {
        graphics.fill(this.getX(), this.getY() - 2, this.getRight(), this.getY(), 0xFF45454E);
        graphics.fill(this.getX(), this.getBottom(), this.getRight(), this.getBottom() + 2, 0xFF45454E);
    }

    @Override
    protected void extractScrollbar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (this.maxScrollAmount() <= 0) {
            return;
        }
        int x = this.scrollBarX();
        graphics.fill(x, this.getY(), x + this.scrollbarWidth(), this.getBottom(), 0xFF121214);
        int handleY = this.scrollBarY();
        graphics.fill(x, handleY, x + this.scrollbarWidth(), handleY + this.scrollerHeight(), 0xFF8E8E98);
    }
}
