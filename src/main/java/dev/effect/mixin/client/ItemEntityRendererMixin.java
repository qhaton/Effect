package dev.effect.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.effect.EffectConfig;
import dev.effect.client.GroundedItemState;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ItemPhysic-style item physics (own implementation, MIT-inspired behaviour):
 * grounded items lie flat on the floor (the card is rotated a quarter turn
 * around X after the vanilla yaw spin, bobbing is suppressed), stack copies
 * spread sideways instead of upward, and airborne items tumble around X in
 * addition to the vanilla slow yaw spin. Everything is gated by
 * {@code flatItemDrops}; vanilla behaviour is kept when it is off.
 */
@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void effect$markGrounded(ItemEntity entity, ItemEntityRenderState state, float partialTicks, CallbackInfo ci) {
        ((GroundedItemState) (Object) state).effect$setGrounded(entity.onGround());
    }

    private static boolean effect$flatEnabled(ItemEntityRenderState state) {
        return EffectConfig.get().flatItemDrops;
    }

    private static boolean effect$isGrounded(ItemEntityRenderState state) {
        return ((GroundedItemState) (Object) state).effect$isGrounded();
    }

    @Redirect(method = "submit", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void effect$flatBob(PoseStack pose, float x, float y, float z, @Local ItemEntityRenderState state) {
        if (effect$flatEnabled(state) && effect$isGrounded(state)) {
            // y = bob + minOffsetY; drop the bob so the card rests on the floor.
            float bob = Mth.sin(state.ageInTicks / 10.0F + state.bobOffset) * 0.1F + 0.1F;
            pose.translate(x, y - bob, z);
        } else {
            pose.translate(x, y, z);
        }
    }

    @Redirect(method = "submit", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionfc;)V"))
    private void effect$flatOrTumble(PoseStack pose, org.joml.Quaternionfc rotation, @Local ItemEntityRenderState state) {
        if (!effect$flatEnabled(state)) {
            pose.mulPose(rotation);
            return;
        }
        if (effect$isGrounded(state)) {
            // Grounded: NO vanilla yaw spin (the card would rotate on the
            // floor) and no bob — just lay the card flat once. Local +Z
            // (front face) turns into world +Y.
            pose.mulPose(Axis.XP.rotation(-Mth.HALF_PI));
        } else {
            // Airborne: vanilla yaw spin + tumble proportional to render age.
            pose.mulPose(rotation);
            pose.mulPose(Axis.XP.rotation(state.ageInTicks * 0.15F));
        }
    }

    // Pinned to the 6-arg (AABB) overload: the 5-arg overload is a delegate
    // with no translate calls, and name-only matching would fail it first.
    @Redirect(method = "submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private static void effect$flatSpread(PoseStack pose, float x, float y, float z, @Local ItemClusterRenderState state) {
        if (x == 0.0F && y == 0.0F && z != 0.0F
                && EffectConfig.get().flatItemDrops
                && state instanceof GroundedItemState grounded
                && grounded.effect$isGrounded()) {
            // Stack copies separate along local Z; after the flat rotation that
            // would stack them vertically — spread along local X instead.
            pose.translate(z, 0.0F, 0.0F);
        } else {
            pose.translate(x, y, z);
        }
    }
}
