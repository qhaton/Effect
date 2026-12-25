package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Optional client-only draw-distance culling.
 *
 * <p>This is deliberately an experimental visual setting, not a gameplay
 * optimization. The camera entity, crosshair target, passengers/vehicles and
 * leashed entities are exempt so their visual connections remain intact.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRenderCullMixin {

    @Shadow
    protected abstract boolean affectedByCulling(Entity entity);

    @Inject(
            method = "shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void effect$cullRender(
            Entity entity,
            Frustum frustum,
            double camX, double camY, double camZ,
            CallbackInfoReturnable<Boolean> cir
    ) {
        EffectConfig cfg = EffectConfig.get();
        if (!cfg.enableEntityRenderCulling) {
            return;
        }

        // Vanilla keeps entities whose renderer cannot cull them (dragon,
        // lightning, fishing hook) — honour the same escape hatch before
        // applying the distance rule, or those entities would disappear.
        if (!this.affectedByCulling(entity)) {
            return;
        }

        // Vanilla's own per-entity render check is baked into shouldRender too.
        if (!entity.shouldRender(camX, camY, camZ)) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || entity == minecraft.getCameraEntity() || entity == minecraft.crosshairPickEntity) {
            return;
        }
        if (entity.getVehicle() != null || !entity.getPassengers().isEmpty()) {
            return;
        }
        // Exempt only entities leashed right now: the follower renders the
        // leash line, so culling it would erase the connection. Being Leashable
        // (which most living entities are) must not disable culling.
        if (entity instanceof Leashable leashable && leashable.isLeashed()) {
            return;
        }

        AABB box = entity.getBoundingBox();
        if (box.hasNaN()) {
            return;
        }
        double closestX = Math.max(box.minX, Math.min(camX, box.maxX));
        double closestY = Math.max(box.minY, Math.min(camY, box.maxY));
        double closestZ = Math.max(box.minZ, Math.min(camZ, box.maxZ));
        double dx = closestX - camX;
        double dy = closestY - camY;
        double dz = closestZ - camZ;
        double distanceSq = dx * dx + dy * dy + dz * dz;
        if (distanceSq > cfg.entityRenderCullDistanceSq()) {
            cir.setReturnValue(false);
        }
    }
}
