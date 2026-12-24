package dev.effect;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * File-based configuration for Effect.
 *
 * Loaded from {@code <config>/effect.json}. If the file does not exist it is
 * created with the default values below. All optimizations are OFF by default
 * so the first run behaves like vanilla; flip them on to measure the effect.
 */
public final class EffectConfig {

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("effect.json");

	// ---- Entity logic / physics ----
	/** Skip ticking entities that are far from every player (server side). */
	public boolean enableEntityTickCulling = false;
	/** Radius in blocks within which entities are always ticked. */
	public int entityTickCullRadius = 128;

	// ---- Rendering ----
	/** Stop rendering entities beyond a configurable distance from the camera. */
	public boolean enableEntityRenderCulling = false;
	/** Render cull distance in blocks (squared at runtime). */
	public double entityRenderCullDistance = 96.0;

	// ---- Lighting ----
	/** Placeholder for the lighting optimization (coming next iteration). */
	public boolean enableFastLighting = false;

	// ---- Particles ----
	/** Cap the number of simultaneously alive particles on the client. */
	public boolean enableParticleLimit = false;
	public int maxParticles = 2000;

	private static EffectConfig INSTANCE;

	public static EffectConfig get() {
		if (INSTANCE == null) {
			INSTANCE = load();
		}
		return INSTANCE;
	}

	private static EffectConfig load() {
		EffectConfig cfg = new EffectConfig();
		try {
			if (Files.exists(PATH)) {
				String text = Files.readString(PATH);
				JsonObject obj = GSON.fromJson(text, JsonObject.class);
				if (obj != null) {
					if (obj.has("enableEntityTickCulling")) cfg.enableEntityTickCulling = obj.get("enableEntityTickCulling").getAsBoolean();
					if (obj.has("entityTickCullRadius")) cfg.entityTickCullRadius = obj.get("entityTickCullRadius").getAsInt();
					if (obj.has("enableEntityRenderCulling")) cfg.enableEntityRenderCulling = obj.get("enableEntityRenderCulling").getAsBoolean();
					if (obj.has("entityRenderCullDistance")) cfg.entityRenderCullDistance = obj.get("entityRenderCullDistance").getAsDouble();
					if (obj.has("enableFastLighting")) cfg.enableFastLighting = obj.get("enableFastLighting").getAsBoolean();
					if (obj.has("enableParticleLimit")) cfg.enableParticleLimit = obj.get("enableParticleLimit").getAsBoolean();
					if (obj.has("maxParticles")) cfg.maxParticles = obj.get("maxParticles").getAsInt();
				}
			} else {
				if (PATH.getParent() != null) Files.createDirectories(PATH.getParent());
				Files.writeString(PATH, GSON.toJson(cfg));
				EffectMod.LOGGER.info("[Effect] wrote default config to {}", PATH);
			}
		} catch (IOException | RuntimeException e) {
			EffectMod.LOGGER.warn("[Effect] failed to load config, using defaults: {}", e.getMessage());
		}
		return cfg;
	}

	public double entityRenderCullDistanceSq() {
		return entityRenderCullDistance * entityRenderCullDistance;
	}
}
