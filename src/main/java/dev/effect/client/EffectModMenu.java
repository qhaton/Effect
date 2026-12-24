package dev.effect.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * ModMenu integration (optional).
 *
 * ModMenu queries the {@code "modmenu"} entrypoint and, if the returned
 * factory is non-null, shows a "Config" button next to Effect in the mod
 * list. Clicking it opens {@link EffectConfigScreen}.
 *
 * If ModMenu is not installed this class is never loaded, so Effect works
 * fine without it. Compiled against {@code com.terraformersmc:modmenu}
 * (compile-only); the interface is provided by ModMenu at runtime.
 */
public class EffectModMenu implements ModMenuApi {

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return EffectConfigScreen::new;
	}
}
