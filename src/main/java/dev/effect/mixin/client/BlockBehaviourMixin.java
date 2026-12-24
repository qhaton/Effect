package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LeavesBlock;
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
 *
 * <p>With {@code cullLeaves} on it also hides faces shared by two leaf
 * blocks (Cull Leaves): fancy leaves normally render every interior face of
 * a canopy, which costs fill rate; the base hook is reached exactly in that
 * mode because {@code LeavesBlock.skipRendering} short-circuits only in the
 * fast/already-culling mode.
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
        if (EffectConfig.get().cullLeaves
                && state.getBlock() instanceof LeavesBlock
                && neighborState.getBlock() instanceof LeavesBlock) {
            cir.setReturnValue(true);
        }
    }
}
