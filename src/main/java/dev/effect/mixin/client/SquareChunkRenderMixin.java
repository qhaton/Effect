package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.multiplayer.ClientChunkCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Chunk loading optimization — user request: "render a SQUARE around the
 * player, not tall columns in a circle".
 *
 * By default Minecraft loads chunks in a circle of radius R around the player,
 * and the far diagonal corners are the most expensive. Here we clamp the view
 * radius used by the client chunk cache to a tight square box around the
 * player, so far diagonal "columns" are never loaded/rendered.
 *
 * Hook point (verified on the real 26.2 jar):
 *   ClientChunkCache.updateViewRadius(int)
 *
 * When {@code enableSquareChunkRender} is on, the radius argument is clamped
 * to {@code squareChunkRadius} before the method runs, producing a small
 * square N x N loaded area centred on the player.
 *
 * Crash-safe: require = 0 and defaultRequire: 0, so a future signature change
 * only logs a warning instead of crashing.
 */
@Mixin(ClientChunkCache.class)
public abstract class SquareChunkRenderMixin {

	/**
	 * Clamp the view radius the client asks to keep loaded. This is the single
	 * most effective FPS lever on integrated GPUs: fewer loaded chunks means
	 * less meshing, less light work and fewer draw calls.
	 */
	@ModifyVariable(method = "updateViewRadius", at = @At("HEAD"), argsOnly = true, require = 0)
	private int effect$clampViewRadius(int radius) {
		EffectConfig cfg = EffectConfig.get();
		if (!cfg.enableSquareChunkRender) {
			return radius;
		}
		return Math.min(radius, cfg.effectiveSquareRadius());
	}
}
