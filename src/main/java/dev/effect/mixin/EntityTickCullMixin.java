package dev.effect.mixin;

import dev.effect.EffectConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Entity logic / physics optimization.
 *
 * When enabled, entities that are farther than {@code entityTickCullRadius}
 * from EVERY player stop being ticked on the server. This is a real FPS/CPU
 * win on entity-heavy servers and sim-heavy singleplayer, at the cost of
 * distant entities "freezing" (a common trade-off in performance mods).
 *
 * Players, ridden entities and entities carrying passengers are never culled
 * to avoid breaking vehicles and the local player.
 *
 * Crash-safe: {@code require = 0} means that if the target method name ever
 * changes in a future Minecraft version the mixin is simply skipped (with a
 * console warning) instead of crashing the game.
 */
@Mixin(Entity.class)
public abstract class EntityTickCullMixin {

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
	private void effect$cullTick(CallbackInfo ci) {
		EffectConfig cfg = EffectConfig.get();
		if (!cfg.enableEntityTickCulling) {
			return;
		}

		Entity self = (Entity) (Object) this;

		// Never freeze the local player or anything involved in riding.
		if (self instanceof PlayerEntity) return;
		if (self.hasPassengers() || self.isRiding()) return;

		var world = self.getEntityWorld();
		if (!(world instanceof ServerWorld)) return; // only cull on the server/sim side

		double radiusSq = (double) cfg.entityTickCullRadius * cfg.entityTickCullRadius;
		for (var player : world.getPlayers()) {
			if (self.squaredDistanceTo(player) <= radiusSq) {
				return; // someone is near -> keep ticking
			}
		}

		// No player within radius: skip the tick entirely.
		ci.cancel();
	}
}
