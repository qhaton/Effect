package dev.effect.client;

/**
 * Mixin-added flag on {@code ItemEntityRenderState}: whether the entity stood
 * on ground when its render state was extracted. Lets the renderer mixin lay
 * the item flat without keeping per-entity state on the renderer itself.
 */
public interface GroundedItemState {
    void effect$setGrounded(boolean grounded);

    boolean effect$isGrounded();
}
