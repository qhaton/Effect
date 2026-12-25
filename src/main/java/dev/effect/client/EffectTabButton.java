package dev.effect.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Flat text tab for the Effect settings screen. The active tab is drawn in
 * bright text with a 2px underline; the others are muted and brighten on
 * hover. No box or outline, so the row reads as one header line.
 */
public final class EffectTabButton extends Button {

    private static final int TEXT_ACTIVE = 0xFFF0F0F5;
    private static final int TEXT_IDLE = 0xFF9A9AA6;
    private static final int TEXT_HOVER = 0xFFD8D8E0;
    private static final int UNDERLINE = 0xFFF0F0F5;

    private final String label;
    private boolean selected;

    public EffectTabButton(int x, int y, int width, int height, String label, OnPress onPress) {
        super(x, y, width, height, Component.literal(label), onPress, supplier -> supplier.get());
        this.label = label;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        var font = Minecraft.getInstance().font;
        int color = this.selected ? TEXT_ACTIVE : this.isHoveredOrFocused() ? TEXT_HOVER : TEXT_IDLE;
        int textX = this.getX() + (this.getWidth() - font.width(this.label)) / 2;
        int textY = this.getY() + (this.getHeight() - 8) / 2;
        graphics.text(font, this.label, textX, textY, color);
        if (this.selected) {
            graphics.fill(this.getX() + 6, this.getBottom() - 2, this.getRight() - 6, this.getBottom(), UNDERLINE);
        }
    }
}
