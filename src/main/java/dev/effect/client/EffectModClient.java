package dev.effect.client;

import dev.effect.EffectMod;
import net.fabricmc.api.ClientModInitializer;

public class EffectModClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		EffectMod.LOGGER.info("[Effect] client initialized");
	}
}
