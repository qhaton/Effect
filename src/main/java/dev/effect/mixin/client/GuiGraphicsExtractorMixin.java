package dev.effect.mixin.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * MC-157252: the 15x15 crosshair is placed with integer division of an odd
 * size, leaving it half a GUI pixel off centre — the offset grows with the
 * GUI scale (up to several physical pixels).
 *
 * <p>The fix lives inside {@code GuiGraphicsExtractor.blitSprite} rather
 * than at the call site in {@code Hud}: the blit method is the one piece of
 * the HUD pipeline every element passes through (so it is never rewritten
 * by other mods), while the {@code Hud.extractCrosshair} call site proved
 * unstable in the wild — on a real setup the injection found 0 targets and
 * crashed the launch, even though the vanilla call is present in the 26.2
 * sources. The redirect intercepts the internal 6-arg to 7-arg delegation
 * and is gated to the main crosshair sprite only (15x15,
 * {@code minecraft:hud/crosshair}); attack indicator sprites (16x16, 16x4)
 * and the 10-arg progress blit pass through untouched.
 *
 * <p>{@code require = 0}: if the delegation ever disappears upstream, the
 * fix silently disables itself (vanilla positioning is kept) instead of
 * failing the launch.
 */
@Mixin(GuiGraphicsExtractor.class)
public class GuiGraphicsExtractorMixin {

    @Redirect(
            method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
            require = 0,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V"
            )
    )
    private void effect$centerCrosshair(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite,
                                        int x, int y, int width, int height, int color) {
        boolean mainCrosshair = pipeline == RenderPipelines.CROSSHAIR
                && width == 15 && height == 15
                && "minecraft".equals(sprite.getNamespace())
                && "hud/crosshair".equals(sprite.getPath());
        if (!mainCrosshair) {
            graphics.blitSprite(pipeline, sprite, x, y, width, height, color);
            return;
        }
        // Centre the native 15x15 sprite exactly. Vanilla places it with integer
        // division of an odd size, leaving it half a GUI pixel off centre; the
        // fractional remainder is applied through the pose.
        float exactX = (graphics.guiWidth() - width) / 2.0f;
        float exactY = (graphics.guiHeight() - height) / 2.0f;
        int px = (int) Math.floor(exactX);
        int py = (int) Math.floor(exactY);
        float dx = exactX - px;
        float dy = exactY - py;
        if (dx != 0.0f || dy != 0.0f) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(dx, dy);
            graphics.blitSprite(pipeline, sprite, px, py, width, height, color);
            graphics.pose().popMatrix();
        } else {
            graphics.blitSprite(pipeline, sprite, px, py, width, height, color);
        }
    }
}
