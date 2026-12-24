package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Rendering optimization.
 *
 * When enabled, entities farther than {@code entityRenderCullDistance} from the
 * camera are not rendered at all. This is the single biggest client-side FPS
 * lever in entity-dense scenes (farms, mob grinder AFKs, crowded hubs).
 *
 * Default OFF because it changes visuals (entities pop in at the cull radius).
 * Turn it on to measure the FPS gain, then tune the distance.
 *
 * Crash-safe: {@code require = 0} + the client mixin config uses
 * {@code defaultRequire: 0}, so a method-name drift only logs a warning.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRenderCullMixin {

	@Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
	private void effect$cullRender(
			Entity entity,
			double x, double y, double z,
			float yaw, float tickDelta,
			MatrixStack matrices,
			VertexConsumerProvider vertexConsumers,
			int light,
			CallbackInfo ci) {

		EffectConfig cfg = EffectConfig.get();
		if (!cfg.enableEntityRenderCulling) {
			return;
		}

		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.player == null) {
			return;
		}

		double dx = entity.getX() - client.player.getX();
		double dy = entity.getY() - client.player.getY();
		double dz = entity.getZ() - client.player.getZ();
		double distSq = dx * dx + dy * dy + dz * dz;

		if (distSq > cfg.entityRenderCullDistanceSq()) {
			ci.cancel();
		}
	}
}
