package dev.effect.client;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** Pairs a draggable slider with an unrestricted, crash-protected numeric field. */
public final class EffectNumericSetting {
    private final EffectSliderButton slider;
    private final EffectNumericEditBox editor;
    private final Consumer<Double> setter;
    private final boolean integer;
    private double currentValue;
    private boolean updating;

    public EffectNumericSetting(
            Font font, String label, double initialValue, double dragMin, double dragMax,
            boolean integer, Consumer<Double> setter
    ) {
        this.setter = setter;
        this.integer = integer;
        this.currentValue = sanitize(initialValue, integer);

        this.slider = new EffectSliderButton(
                0, 0, 150, 20, label, this.currentValue, dragMin, dragMax, integer,
                () -> this.currentValue, this::fromSlider
        );
        this.editor = new EffectNumericEditBox(
                font, 0, 0, 150, 20, Component.literal(label + " numeric value"), !integer
        );
        this.editor.setValue(format(this.currentValue, integer));
        this.editor.setResponder(this::fromEditor);
    }

    public EffectSliderButton slider() {
        return this.slider;
    }

    public EffectNumericEditBox editor() {
        return this.editor;
    }

    private void fromSlider(double value) {
        if (this.updating) {
            return;
        }
        this.updating = true;
        try {
            this.currentValue = sanitize(value, this.integer);
            this.setter.accept(this.currentValue);
            this.editor.setValue(format(this.currentValue, this.integer));
            this.slider.setExternalValue(this.currentValue);
            this.editor.setTextColor(EffectNumericEditBox.VALID_COLOR);
        } catch (RuntimeException e) {
            this.editor.setTextColor(EffectNumericEditBox.ERROR_COLOR);
        } finally {
            this.updating = false;
        }
    }

    private void fromEditor(String text) {
        if (this.updating) {
            return;
        }
        try {
            double value = this.integer ? Integer.parseInt(text) : Double.parseDouble(text);
            if (!Double.isFinite(value)) {
                throw new NumberFormatException("non-finite");
            }
            this.currentValue = value;
            this.setter.accept(value);
            this.slider.setExternalValue(value);
            this.editor.setTextColor(EffectNumericEditBox.VALID_COLOR);
        } catch (RuntimeException e) {
            // Keep the typed text so the user can correct it; never apply a
            // partial value such as "-", "1.", or an infinite double.
            this.editor.setTextColor(EffectNumericEditBox.ERROR_COLOR);
        }
    }

    private static double sanitize(double value, boolean integer) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return integer ? Math.rint(value) : value;
    }

    public static String format(double value, boolean integer) {
        if (!Double.isFinite(value)) {
            return "0";
        }
        if (integer) {
            return Long.toString(Math.round(value));
        }
        // Whole doubles print without a fractional tail (no "96.0").
        double rounded = Math.rint(value);
        return rounded == value ? Long.toString(Math.round(rounded)) : Double.toString(value);
    }
}
