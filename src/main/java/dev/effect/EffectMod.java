package dev.effect;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EffectMod implements ModInitializer {

    public static final String MOD_ID = "effect";
    public static final Logger LOGGER = LoggerFactory.getLogger("Effect");

    @Override
    public void onInitialize() {
        // Config loads lazily on first use. The /effect status command is
        // registered client-side in EffectModClient so it also works on
        // multiplayer servers that do not have this mod installed.
    }
}
