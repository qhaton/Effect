package dev.effect.mixin.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.effect.client.EffectNumericEditBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Frosted-glass input field: replaces the vanilla {@code widget/text_field}
 * sprite on Effect numeric fields with a translucent dark fill and a hairline
 * outline, so the blurred world behind the field stays visible. Vanilla
 * fields are untouched (the sprite call is delegated through for them).
 */
@Mixin(EditBox.class)
public abstract class EffectEditBoxMixin {

    @Redirect(
            method = "extractWidgetRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"
            )
    )
    private void effect$frostedInputBox(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite,
                                        int x, int y, int width, int height) {
        if (!(((EditBox) (Object) this) instanceof EffectNumericEditBox)) {
            graphics.blitSprite(pipeline, sprite, x, y, width, height);
            return;
        }
        boolean focused = ((EditBox) (Object) this).isFocused();
        graphics.fill(x, y, x + width, y + height, focused ? 0xC0171822 : 0x9E181C24);
        graphics.outline(x, y, width, height, focused ? 0xFFF0F0F5 : 0xFF6A6A76);
    }
}
