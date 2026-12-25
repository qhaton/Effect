package dev.effect.client;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * Builds the numeric {@link EffectNumericEditBox} used inside an
 * {@link EffectSettingRow}: filtering, min/max clamping and crash-protected
 * parsing live here so the screen code stays small.
 */
public final class EffectNumericSetting {

    private EffectNumericSetting() {
    }

    public static EffectNumericEditBox createEditor(
            Font font, String label, double initialValue, double min, double max,
            boolean integer, Consumer<Double> setter
    ) {
        EffectNumericEditBox editor = new EffectNumericEditBox(
                font, 0, 0, 84, 16, Component.literal(label + " value"), !integer
        );
        editor.setValue(format(initialValue, integer));
        editor.setCommitHandler(value -> {
            setter.accept(integer ? Math.rint(value) : value);
            editor.setValue(format(value, integer));
        });
        editor.setResponder(text -> {
            try {
                double value = integer ? Integer.parseInt(text.trim()) : Double.parseDouble(text.trim());
                if (!Double.isFinite(value)) {
                    throw new NumberFormatException("non-finite");
                }
                // Clamp to the slider range on commit, not while typing.
                editor.setPendingValue(Math.max(min, Math.min(max, value)));
                editor.setTextColor(EffectNumericEditBox.VALID_COLOR);
            } catch (RuntimeException e) {
                // Keep the typed text so the user can correct it; never apply
                // a partial value such as "-", "1." or an infinite double.
                editor.clearPendingValue();
                editor.setTextColor(EffectNumericEditBox.ERROR_COLOR);
            }
        });
        return editor;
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
