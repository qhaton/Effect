package dev.effect.mixin.client;

import dev.effect.client.GroundedItemState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Stores {@code entity.onGround()} on the render state so the renderer mixin
 * can switch between the flat grounded pose and the airborne tumble.
 */
@Mixin(ItemEntityRenderState.class)
public class ItemEntityRenderStateMixin implements GroundedItemState {

    @Unique
    private boolean effect$grounded;

    @Override
    public void effect$setGrounded(boolean grounded) {
        this.effect$grounded = grounded;
    }

    @Override
    public boolean effect$isGrounded() {
        return this.effect$grounded;
    }
}
