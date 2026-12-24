package dev.effect.client;

import dev.effect.EffectConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.network.chat.Component;

public class EffectModClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // Client command: works in singleplayer and on multiplayer servers
        // without Effect, because it never touches the server command tree.
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommands.literal("effect")
                        .then(ClientCommands.literal("status").executes(ctx -> {
                            EffectConfig cfg = EffectConfig.get();
                            ctx.getSource().sendFeedback(Component.literal(
                                    "[Effect] entityRenderCull=" + cfg.enableEntityRenderCulling
                                            + " (distance=" + cfg.entityRenderCullDistance + "), "
                                            + "particleLimit=" + cfg.enableParticleLimit
                                            + " (max=" + cfg.maxParticles + "), "
                                            + "interfaceFpsLimit=" + cfg.effectiveInterfaceFpsLimit()
                                            + ", telemetry=disabled"
                            ));
                            return 1;
                        }))));
    }
}
