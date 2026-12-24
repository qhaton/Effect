package dev.effect.client;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.DoubleSupplier;

/** A slider for comfortable dragging; the adjacent text field is not range-limited. */
public final class EffectSliderButton extends AbstractSliderButton {
    private final String label;
    private final DoubleSupplier getter;
    private final double dragMin;
    private final double dragMax;
    private final boolean integer;
    private final Consumer<Double> onChange;

    public EffectSliderButton(
            int x, int y, int width, int height, String label, double initialValue,
            double dragMin, double dragMax, boolean integer,
            DoubleSupplier getter, Consumer<Double> onChange
    ) {
        super(x, y, width, height, Component.literal(label), normalize(initialValue, dragMin, dragMax));
        this.label = label;
        this.getter = getter;
        this.dragMin = dragMin;
        this.dragMax = dragMax;
        this.integer = integer;
        this.onChange = onChange;
        this.updateMessage();
    }

    @Override
    protected void updateMessage() {
        this.setMessage(Component.literal(this.label + ": " + EffectNumericSetting.format(this.getter.getAsDouble(), this.integer)));
    }

    @Override
    protected void applyValue() {
        double value = this.dragMin + this.value * (this.dragMax - this.dragMin);
        if (this.integer) {
            value = Math.rint(value);
        }
        this.onChange.accept(value);
    }

    /** Synchronize the handle after numeric text entry without applying another value. */
    public void setExternalValue(double value) {
        this.value = normalize(value, this.dragMin, this.dragMax);
        this.updateMessage();
    }

    private static double normalize(double value, double min, double max) {
        if (!Double.isFinite(value) || max == min) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, (value - min) / (max - min)));
    }
}
