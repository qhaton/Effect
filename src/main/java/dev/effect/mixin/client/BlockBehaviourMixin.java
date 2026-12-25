package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hides faces shared by two transparent blocks of the same kind (glass,
 * tinted glass, stained glass), so a wall of glass reads as one connected
 * pane instead of a grid of internal borders.
 *
 * <p>Vanilla already does this for {@code HalfTransparentBlock} via its own
 * {@code skipRendering} override; glass uses {@code TransparentBlock} and
 * renders every internal face. The hook sits on the base method that
 * {@code Block.shouldRenderFace} consults, and only ever returns early for
 * same-block transparent pairs, so unrelated rendering is untouched.
 */
@Mixin(BlockBehaviour.class)
public class BlockBehaviourMixin {

    @Inject(method = "skipRendering", at = @At("HEAD"), cancellable = true)
    private void effect$connectedGlass(BlockState state, BlockState neighborState, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (EffectConfig.get().connectedGlass
                && state.getBlock() == neighborState.getBlock()
                && state.getBlock() instanceof TransparentBlock) {
            cir.setReturnValue(true);
            return;
        }
    }
}
