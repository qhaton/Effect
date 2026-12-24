package dev.effect.client;

import net.fabricmc.api.ClientModInitializer;

public class EffectModClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // Client mixins are registered through effect.client.mixins.json.
        // Keep this entrypoint free of network/logging side effects.
    }
}
