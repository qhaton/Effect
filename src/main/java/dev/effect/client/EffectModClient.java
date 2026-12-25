package dev.effect.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.effect.EffectConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class EffectModClient implements ClientModInitializer {

    /**
     * Sort key for containers/inventories (client sort). KeyMapping's
     * constructor registers it in the global mapping list, so keyboard
     * dispatch feeds clicks to it even without a controls-screen entry.
     */
    private static final KeyMapping SORT_KEY = new KeyMapping(
            "key.effect.sort", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, KeyMapping.Category.INVENTORY);

    @Override
    public void onInitializeClient() {
        // Connected glass: fabric model wrapper (Continuity-style) - see
        // ConnectedGlassModels for why this must NOT be a ModelBlockRenderer
        // hook (fabric-api redirects the vanilla tessellation away).
        ConnectedGlassModels.init();
        OreGlowModels.init();

        // Dynamic light sources: rebuilt each tick, read by mesh building.
        ClientTickEvents.END_CLIENT_TICK.register(DynamicLights::clientTick);

        // Client sort: fires when a container screen is open (guarded inside).
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (SORT_KEY.consumeClick()) {
                ClientSort.sortOpenScreen(client);
            }
        });
        // Advances a running container sort a few clicks per tick.
        ClientTickEvents.END_CLIENT_TICK.register(ClientSort::tick);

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
