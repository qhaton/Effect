package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.resources.language.LanguageManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Language optimization — user request: "fast language update".
 *
 * Changing the language in vanilla triggers a full resource-manager reload,
 * which reloads EVERY resource pack (textures, models, sounds...) and causes a
 * noticeable freeze even though only the language files changed. Verified on
 * the real 26.2 jar:
 *   net.minecraft.client.resources.language.LanguageManager#setSelected(String)
 *   net.minecraft.client.resources.language.LanguageManager#onResourceManagerReload(ResourceManager)
 *
 * When {@code enableFastLanguageReload} is on, re-selecting the language that
 * is ALREADY active is a complete no-op (vanilla still reloads everything in
 * that case in some paths). This removes the freeze from the common case:
 * opening the language screen and confirming without actually changing the
 * language, or the game re-applying the same language during startup.
 *
 * This is the conservative, always-safe part of "fast language update". A
 * deeper optimization (swapping only the language map without any resource
 * reload) needs the ClientLanguage internals and comes in a later iteration.
 *
 * Crash-safe: require = 0 and defaultRequire: 0, so a future signature change
 * only logs a warning instead of crashing.
 */
@Mixin(LanguageManager.class)
public abstract class FastLanguageReloadMixin {

	/** The language code currently applied, tracked by the mixin. */
	@Unique
	private String effect$currentLanguage = null;

	@Inject(method = "setSelected", at = @At("HEAD"), cancellable = true, require = 0)
	private void effect$skipRedundantLanguageReload(String languageCode, CallbackInfo ci) {
		EffectConfig cfg = EffectConfig.get();
		if (!cfg.enableFastLanguageReload) {
			return;
		}
		if (languageCode != null && languageCode.equals(this.effect$currentLanguage)) {
			// Same language re-applied -> skip the expensive full reload.
			ci.cancel();
			return;
		}
		this.effect$currentLanguage = languageCode;
	}
}
