package dev.effect.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Numeric text input with filtering for typed and pasted characters. */
public final class EffectNumericEditBox extends EditBox {
    public static final int VALID_COLOR = 0xFFEDEDF2;
    public static final int ERROR_COLOR = 0xFFFF7A7A;

    private final boolean decimal;

    /** Parsed, clamped value waiting to be applied; NaN when nothing is pending. */
    private double pendingValue = Double.NaN;
    private java.util.function.Consumer<Double> commitHandler;

    public EffectNumericEditBox(Font font, int x, int y, int width, int height, Component narration, boolean decimal) {
        super(font, x, y, width, height, narration);
        this.decimal = decimal;
        this.setMaxLength(32);
        this.setTextColor(VALID_COLOR);
    }

    /** Remember a valid parsed value; it is applied on {@link #commitPending()}. */
    public void setPendingValue(double value) {
        this.pendingValue = value;
    }

    /** Invalid or partial input: nothing may be applied until the text is valid again. */
    public void clearPendingValue() {
        this.pendingValue = Double.NaN;
    }

    public void setCommitHandler(java.util.function.Consumer<Double> handler) {
        this.commitHandler = handler;
    }

    /**
     * Apply the pending value, if any. Called when the field loses focus and
     * when the screen closes, so intermediate keystrokes (e.g. "9" on the way
     * to "96") never reach the config.
     */
    public void commitPending() {
        if (Double.isNaN(this.pendingValue) || this.commitHandler == null) {
            return;
        }
        this.commitHandler.accept(this.pendingValue);
        this.pendingValue = Double.NaN;
    }

    @Override
    public void setFocused(boolean focused) {
        boolean wasFocused = this.isFocused();
        super.setFocused(focused);
        if (wasFocused && !focused) {
            commitPending();
        }
    }

    @Override
    public void insertText(String input) {
        StringBuilder filtered = new StringBuilder(input.length());
        for (int offset = 0; offset < input.length();) {
            int codePoint = input.codePointAt(offset);
            boolean digit = codePoint >= '0' && codePoint <= '9';
            boolean sign = codePoint == '-' || codePoint == '+';
            boolean dot = decimal && codePoint == '.';
            if (digit || sign || dot) {
                filtered.appendCodePoint(codePoint);
            }
            offset += Character.charCount(codePoint);
        }
        super.insertText(filtered.toString());
    }
}
