package dev.effect.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Numeric text input with filtering for typed and pasted characters. */
public final class EffectNumericEditBox extends EditBox {
    public static final int VALID_COLOR = 0xFFE8EDF5;
    public static final int ERROR_COLOR = 0xFFFF7A7A;

    private final boolean decimal;

    public EffectNumericEditBox(Font font, int x, int y, int width, int height, Component narration, boolean decimal) {
        super(font, x, y, width, height, narration);
        this.decimal = decimal;
        this.setMaxLength(32);
        this.setTextColor(VALID_COLOR);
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
