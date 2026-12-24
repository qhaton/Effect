package dev.effect.mixin.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * MC-157252: the 15x15 crosshair is placed with integer division of an odd
 * size, leaving it half a GUI pixel off centre — the offset grows with the
 * GUI scale (up to several physical pixels). Recomputes the exact fractional
 * offset and nudges the pose before the blit, so odd-sized sprites from
 * resource packs also land dead centre.
 */
@Mixin(Hud.class)
public class HudMixin {

    @Redirect(
            method = "extractCrosshair",
            at = @At(
                    value = "INVOKE",
                    ordinal = 0,
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/renderer/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"
            )
    )
    private void effect$centerCrosshair(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height) {
        float dx = (graphics.guiWidth() - width) / 2.0f - x;
        float dy = (graphics.guiHeight() - height) / 2.0f - y;
        if (dx == 0.0f && dy == 0.0f) {
            graphics.blitSprite(pipeline, sprite, x, y, width, height);
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(dx, dy);
        graphics.blitSprite(pipeline, sprite, x, y, width, height);
        graphics.pose().popMatrix();
    }
}
