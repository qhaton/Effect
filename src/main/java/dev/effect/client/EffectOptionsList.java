package dev.effect.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;

import java.util.ArrayList;
import java.util.List;

/** OptionsList with a transparent background and frame-rate-independent smooth scrolling. */
public final class EffectOptionsList extends OptionsList {
    private double targetScroll;
    private long lastEaseNanos;
    private final List<EffectNumericEditBox> editors = new ArrayList<>();

    public EffectOptionsList(Minecraft minecraft, int width, OptionsSubScreen screen) {
        super(minecraft, width, screen);
    }

    /** Register a numeric field so its typed value is applied on commit. */
    public void trackEditor(EffectNumericEditBox editor) {
        this.editors.add(editor);
    }

    /** Apply every numeric field whose typed value has not been committed yet. */
    public void applyUnsavedChanges() {
        for (EffectNumericEditBox editor : this.editors) {
            editor.commitPending();
        }
    }

    public void clearForTab() {
        applyUnsavedChanges();
        this.editors.clear();
        this.setFocused(null);
        this.clearEntries();
        this.targetScroll = 0.0;
        super.setScrollAmount(0.0);
    }

    /**
     * Wheel input: move the target by {@code delta}. Vanilla computes the wheel
     * position from the visible (still easing) scroll, so fast wheel spins would
     * lose steps; accumulating on the target keeps every notch.
     */
    public void nudgeTarget(double delta) {
        this.targetScroll = Math.max(0.0, Math.min(this.targetScroll + delta, this.maxScrollAmount()));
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
            double step = Smoothing.factor(Smoothing.secondsSince(this.lastEaseNanos), Smoothing.TAU_LIST);
            super.setScrollAmount(current + difference * step);
        }
        this.lastEaseNanos = System.nanoTime();
        super.extractWidgetRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    protected void extractListBackground(GuiGraphicsExtractor graphics) {
        // Fully transparent: the blurred world behind the screen stays
        // visible (any dark fill looked like a black menu).
    }

    @Override
    protected void extractListSeparators(GuiGraphicsExtractor graphics) {
        // No separator lines in the Effect settings list (user request):
        // the header/footer strips are the gray lines above the list and
        // above the bottom buttons.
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
