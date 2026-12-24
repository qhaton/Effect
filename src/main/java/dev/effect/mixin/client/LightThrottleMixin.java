package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lighting optimization — throttle light-engine updates.
 *
 * The light engine is one of the most expensive systems on integrated GPUs
 * (Intel UHD and similar). Every frame the game calls
 * {@code LevelLightEngine.runLightUpdates()} to propagate queued light
 * changes. Verified on the real 26.2 jar:
 *   net.minecraft.world.level.lighting.LevelLightEngine#runLightUpdates()I
 *   net.minecraft.client.multiplayer.ClientLevel#pollLightUpdates()V
 *
 * When {@code enableFastLighting} is on, light updates are only actually run
 * every {@code lightUpdateInterval}-th call (default 2 = half the light work
 * per frame). Light still converges, it just updates a bit less often — in
 * practice the difference is barely visible while the FPS gain on weak GPUs is
 * substantial.
 *
 * Client-side only: this mixin lives in the client mixin config and targets
 * the light engine instance of the ClientLevel.
 *
 * Crash-safe: require = 0 and defaultRequire: 0, so a future signature change
 * only logs a warning instead of crashing.
 */
@Mixin(LevelLightEngine.class)
public abstract class LightThrottleMixin {

	/** Per-engine call counter (each level has its own engine instance). */
	private int effect$lightTickCounter = 0;

	@Inject(method = "runLightUpdates", at = @At("HEAD"), cancellable = true, require = 0)
	private void effect$throttleLightUpdates(CallbackInfoReturnable<Integer> cir) {
		EffectConfig cfg = EffectConfig.get();
		if (!cfg.enableFastLighting) {
			return;
		}
		int interval = cfg.effectiveLightInterval();
		if (interval <= 1) {
			return; // throttling effectively disabled
		}
		// Only run real light updates every N-th call; otherwise report "0
		// updates done this call" so the game continues normally.
		if (++this.effect$lightTickCounter % interval != 0) {
			cir.setReturnValue(0);
		}
	}
}
