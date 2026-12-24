package dev.effect;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EffectMod implements ModInitializer {

    public static final String MOD_ID = "effect";
    public static final Logger LOGGER = LoggerFactory.getLogger("Effect");

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
    }

    private void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("effect")
                .then(Commands.literal("status").executes(ctx -> {
                    EffectConfig cfg = EffectConfig.get();
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            "[Effect] entityRenderCull=" + cfg.enableEntityRenderCulling
                                    + " (distance=" + cfg.entityRenderCullDistance + "), "
                                    + "particleLimit=" + cfg.enableParticleLimit
                                    + " (max=" + cfg.maxParticles + "), "
                                    + "interfaceFpsLimit=" + cfg.effectiveInterfaceFpsLimit()
                                    + ", telemetry=disabled"
                    ), false);
                    return 1;
                }))
        );
    }
}
