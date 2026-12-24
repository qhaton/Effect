package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Rendering optimization — rebuilt for the Minecraft 26.2 render pipeline.
 *
 * In 26.x the old {@code EntityRenderer.render(...)} no longer exists. The
 * renderer now exposes {@code shouldRender(T, Frustum, double camX, double
 * camY, double camZ)} which returns whether the entity is drawn at all. That
 * is the cheapest possible culling point: returning {@code false} here skips
 * building the render state and submitting geometry entirely.
 *
 * When {@code enableEntityRenderCulling} is on, entities farther than
 * {@code entityRenderCullDistance} from the camera are not rendered. This is
 * the biggest client-side FPS lever in entity-dense scenes (mob farms,
 * grinder AFKs, crowded hubs).
 *
 * The local player and anything the camera rides is never culled.
 *
 * Crash-safe: {@code require = 0} + {@code defaultRequire: 0} in the mixin
 * config means a future signature change only logs a warning, never crashes.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRenderCullMixin<T extends Entity> {

	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true, require = 0)
	private void effect$cullRender(
			T entity,
			Frustum frustum,
			double camX, double camY, double camZ,
			CallbackInfoReturnable<Boolean> cir) {

		EffectConfig cfg = EffectConfig.get();
		if (!cfg.enableEntityRenderCulling) {
			return;
		}

		// Never cull the entity the camera is inside / riding.
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = (client != null) ? client.player : null;
		if (player != null && (entity == player || entity.hasPassenger(player) || player.hasPassenger(entity))) {
			return;
		}

		double dx = entity.getX() - camX;
		double dy = entity.getY() - camY;
		double dz = entity.getZ() - camZ;
		double distSq = dx * dx + dy * dy + dz * dz;

		if (distSq > cfg.entityRenderCullDistanceSq()) {
			cir.setReturnValue(Boolean.FALSE);
		}
	}
}
