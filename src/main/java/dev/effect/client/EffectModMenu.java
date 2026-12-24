package dev.effect.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * ModMenu integration: exposes Effect's combined settings screen as the
 * config button target on the Mods screen. Loaded only when ModMenu is
 * present (fabric.mod.json entrypoint "modmenu"); the compile-time
 * dependency is modCompileOnly, so Effect builds and runs without ModMenu.
 */
public final class EffectModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return EffectConfigScreen::new;
    }
}
