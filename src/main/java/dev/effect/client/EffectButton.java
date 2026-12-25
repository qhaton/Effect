package dev.effect.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * A small dark button used by Effect's screen; input remains vanilla Button
 * input. The selected variant gets a subtle accent outline so the active tab
 * stays obvious without a marker glyph next to the label.
 */
public final class EffectButton extends Button {
    private boolean selected;

    public EffectButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, supplier -> supplier.get());
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        int background = !this.active
                ? 0xFF242429
                : this.isHoveredOrFocused() ? 0xFF2E2E36 : this.selected ? 0xFF26262E : 0xFF1D1D22;
        graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), background);
        graphics.outline(this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.selected ? 0xFF8E8E98 : 0xFF4E4E58);
        this.extractDefaultLabel(graphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE));
    }
}
