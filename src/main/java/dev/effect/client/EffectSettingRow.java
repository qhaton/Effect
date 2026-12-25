package dev.effect.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Supplier;

/**
 * One settings row drawn as a single bordered box: the label sits on the
 * left, the value on the right. Two shapes:
 * <ul>
 *   <li><b>numeric</b> — an {@link EffectNumericEditBox} embedded on the
 *       right (forwarded clicks/keys through {@link ContainerEventHandler});</li>
 *   <li><b>action</b> — the whole row is a button (toggles, cycle options);
 *       the right side shows the live value text.</li>
 * </ul>
 * The list re-positions rows through setX/setY/setWidth/setHeight, so the
 * editor is re-laid-out inside those overrides.
 */
public final class EffectSettingRow extends AbstractWidget implements ContainerEventHandler {
    private static final int LABEL_COLOR = 0xFFEDEDF2;
    private static final int VALUE_COLOR = 0xFFC9C9D4;
    private static final int BOX_COLOR = 0x5016161B;
    private static final int BOX_HOVER = 0x66232329;
    private static final int OUTLINE_COLOR = 0x804E4E58;

    private final Font font;
    private final String label;
    private final EffectNumericEditBox editor;
    private final Supplier<Component> valueText;
    private final Runnable onPress;
    private boolean dragging;
    private GuiEventListener focused;

    private EffectSettingRow(
            Font font, int x, int y, int width, int height, String label,
            EffectNumericEditBox editor, Supplier<Component> valueText, Runnable onPress
    ) {
        super(x, y, width, height, Component.literal(label));
        this.font = font;
        this.label = label;
        this.editor = editor;
        this.valueText = valueText;
        this.onPress = onPress;
        this.layoutEditor();
    }

    public static EffectSettingRow numeric(
            Font font, int x, int y, int width, int height, String label, EffectNumericEditBox editor
    ) {
        return new EffectSettingRow(font, x, y, width, height, label, editor, null, null);
    }

    public static EffectSettingRow action(
            Font font, int x, int y, int width, int height, String label,
            Supplier<Component> valueText, Runnable onPress
    ) {
        return new EffectSettingRow(font, x, y, width, height, label, null, valueText, onPress);
    }

    private void layoutEditor() {
        if (this.editor != null) {
            int editorWidth = Math.min(96, Math.max(48, this.getWidth() / 4));
            this.editor.setWidth(editorWidth);
            this.editor.setHeight(this.getHeight() - 4);
            this.editor.setX(this.getRight() - editorWidth - 6);
            this.editor.setY(this.getY() + 2);
        }
    }

    @Override
    public void setX(int x) {
        super.setX(x);
        this.layoutEditor();
    }

    @Override
    public void setY(int y) {
        super.setY(y);
        this.layoutEditor();
    }

    @Override
    public void setWidth(int width) {
        super.setWidth(width);
        this.layoutEditor();
    }

    @Override
    public void setHeight(int height) {
        super.setHeight(height);
        this.layoutEditor();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        // Composite row: narration comes from the embedded editor / the value
        // text; no extra narration of our own.
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        boolean hovered = mouseX >= this.getX() && mouseX < this.getRight()
                && mouseY >= this.getY() && mouseY < this.getBottom();
        int box = this.editor == null && hovered ? BOX_HOVER : BOX_COLOR;
        graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), box);
        graphics.outline(this.getX(), this.getY(), this.getWidth(), this.getHeight(), OUTLINE_COLOR);
        int textY = this.getY() + (this.getHeight() - this.font.lineHeight) / 2;
        graphics.text(this.font, this.label, this.getX() + 8, textY, LABEL_COLOR);
        if (this.editor != null) {
            this.editor.extractWidgetRenderState(graphics, mouseX, mouseY, delta);
        } else if (this.valueText != null) {
            Component value = this.valueText.get();
            graphics.text(this.font, value, this.getRight() - 8 - this.font.width(value), textY, VALUE_COLOR);
        }
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (this.onPress != null) {
            this.onPress.run();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.editor != null) {
            return ContainerEventHandler.super.mouseClicked(event, doubleClick);
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return this.editor == null ? List.of() : List.of(this.editor);
    }

    @Override
    public boolean isDragging() {
        return this.dragging;
    }

    @Override
    public void setDragging(boolean dragging) {
        this.dragging = dragging;
    }

    @Override
    public GuiEventListener getFocused() {
        return this.focused;
    }

    @Override
    public void setFocused(GuiEventListener focused) {
        // 26.2 focus has TWO layers: the container pointer AND a boolean flag
        // on the widget itself (EditBox.canConsumeInput() checks isFocused()).
        // ContainerObjectSelectionList.Entry does the same propagation.
        GuiEventListener previous = this.focused;
        if (previous == focused) {
            return;
        }
        if (previous != null) {
            previous.setFocused(false);
        }
        this.focused = focused;
        if (this.focused != null) {
            this.focused.setFocused(true);
        }
    }
}
