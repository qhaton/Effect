package dev.effect.client;

import dev.effect.client.ClientSort;
import dev.effect.mixin.client.AbstractContainerScreenAccessor;
import dev.effect.mixin.client.ScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

/**
 * Sort button in the same style as the Client Sort mod (TerminalMC): a tiny
 * 13x13 icon button beside the container's right edge. Re-positions whenever
 * the computed layout position actually moves (so it survives window resizes
 * without per-frame writes), is never keyboard-focusable, skips focus-on-click
 * and hit-tests even when inactive (same as the reference).
 *
 * <p>Sprites ship in assets/effect/textures/gui/sprites/widget/ and register
 * in the GUI atlas automatically (the vanilla GUI atlas merges packs); they
 * are copied from the ClientSort mod under Apache-2.0 (see NOTICE.md).
 */
public final class SortButton extends Button {

    private static final Identifier MOD = Identifier.fromNamespaceAndPath("effect", "widget/sort");
    private static final Identifier DISABLED = Identifier.fromNamespaceAndPath("effect", "widget/sort_disabled");
    private static final Identifier HIGHLIGHTED = Identifier.fromNamespaceAndPath("effect", "widget/sort_highlighted");

    private static final WidgetSprites SPRITES = new WidgetSprites(MOD, DISABLED, HIGHLIGHTED);

    private static final int WIDTH = 13;
    private static final int HEIGHT = 13;
    private static final int OFFSET_X = 4;
    private static final int OFFSET_Y = 10;

    private final Screen screen;
    private final AbstractContainerScreen<?> containerScreen;
    private boolean hovering;

    public SortButton(Screen screen, AbstractContainerScreen<?> containerScreen) {
        super(0, 0, WIDTH, HEIGHT, Component.literal("Sort"), b ->
                ClientSort.sortOpenScreen(Minecraft.getInstance()), DEFAULT_NARRATION);
        this.screen = screen;
        this.containerScreen = containerScreen;
        this.active = true;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= this.getX()
                && mouseY >= this.getY()
                && mouseX < this.getX() + WIDTH
                && mouseY < this.getY() + HEIGHT;
    }

    @Override
    protected void extractContents(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        AbstractContainerScreenAccessor acs = (AbstractContainerScreenAccessor) this.containerScreen;
        ScreenAccessor screen = (ScreenAccessor) this.screen;
        int leftPos = acs.effect$getLeftPos();
        int topPos = acs.effect$getTopPos();
        int imageWidth = acs.effect$getImageWidth();
        int screenWidth = screen.effect$getWidth();
        int screenHeight = screen.effect$getHeight();
        int newX = Math.min(leftPos + imageWidth + OFFSET_X, Math.max(0, screenWidth - WIDTH));
        int newY = Math.min(topPos + OFFSET_Y, Math.max(0, screenHeight - HEIGHT));
        if (this.getX() != newX) {
            this.setX(newX);
        }
        if (this.getY() != newY) {
            this.setY(newY);
        }
        Identifier texture = SPRITES.get(this.active, this.isHovered() || this.isFocused());
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, texture, this.getX(), this.getY(), WIDTH, HEIGHT);
        boolean hover = this.isMouseOver(mouseX, mouseY);
        if (hover != this.hovering) {
            this.hovering = hover;
            this.setTooltip(hover ? Tooltip.create(Component.literal("Sort")) : null);
        }
    }

    @Override
    public ComponentPath nextFocusPath(@NotNull FocusNavigationEvent event) {
        return null;
    }

    @Override
    public void setFocused(boolean focused) {
        if (!focused) {
            super.setFocused(false);
        }
    }
}
