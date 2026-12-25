package dev.effect.client;

import dev.effect.EffectConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.network.chat.Component;

public class EffectModClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // Connected glass: fabric model wrapper (Continuity-style) - see
        // ConnectedGlassModels for why this must NOT be a ModelBlockRenderer
        // hook (fabric-api redirects the vanilla tessellation away).
        ConnectedGlassModels.init();

        // Dynamic light sources: rebuilt each tick, read by mesh building.
        ClientTickEvents.END_CLIENT_TICK.register(DynamicLights::clientTick);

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
                                            + "uiFpsCap=" + EffectConfig.INTERFACE_FPS_LIMIT
                                            + ", telemetry=disabled"
                            ));
                            return 1;
                        }))));
    }
}
