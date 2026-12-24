package dev.effect.mixin;

import dev.effect.EffectConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Entity logic / physics optimization — rebuilt for Minecraft 26.2 (Mojang names).
 *
 * When {@code enableEntityTickCulling} is on, non-player entities farther than
 * {@code entityTickCullRadius} from EVERY player stop being ticked on the
 * server. This is a real CPU/FPS win on entity-heavy servers and sim-heavy
 * singleplayer, at the cost of distant entities "freezing" (the standard
 * trade-off in performance mods).
 *
 * Players and anything involved in riding (passengers / vehicles) are never
 * culled, so the local player and transport never break.
 *
 * Crash-safe: {@code require = 0} + {@code defaultRequire: 0} in the mixin
 * config means a method-name drift only logs a warning instead of crashing.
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

		// Never freeze players or anything riding / being ridden.
		if (self instanceof Player) return;
		if (self.isPassenger() || self.hasPassenger(e -> true)) return;

		Level level = self.level();
		if (!(level instanceof ServerLevel serverLevel)) return; // server/sim side only

		double radiusSq = (double) cfg.entityTickCullRadius * cfg.entityTickCullRadius;
		for (Player player : serverLevel.players()) {
			if (self.distanceToSqr(player) <= radiusSq) {
				return; // a player is near -> keep ticking
			}
		}

		// No player within radius: skip the tick entirely.
		ci.cancel();
	}
}
