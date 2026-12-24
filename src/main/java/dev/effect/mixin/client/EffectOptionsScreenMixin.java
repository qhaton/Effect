package dev.effect.mixin.client;

import dev.effect.client.EffectConfigScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Supplier;

/**
 * Replace only the Options -> Video Settings destination with Effect's screen.
 *
 * <p>The redirect keeps using vanilla's own {@code openScreenButton} method,
 * so button position, sizing and input handling remain vanilla. Other option
 * buttons are delegated unchanged. If Sodium is installed, its screen is left
 * alone to avoid two mods competing for the same button.
 */
@Mixin(OptionsScreen.class)
public abstract class EffectOptionsScreenMixin {

	@Shadow
	private Button openScreenButton(Component title, Supplier<Screen> screenSupplier) {
		throw new AssertionError();
	}

	@Redirect(
			method = "init",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/screens/options/OptionsScreen;openScreenButton(Lnet/minecraft/network/chat/Component;Ljava/util/function/Supplier;)Lnet/minecraft/client/gui/components/Button;"
			),
			require = 0
	)
	private Button effect$openEffectGraphicsSettings(
			OptionsScreen screen, Component title, Supplier<Screen> screenSupplier) {
		boolean videoSettings = title != null
				&& title.getString().equals(Component.translatable("options.video").getString());
		if (videoSettings && !FabricLoader.getInstance().isModLoaded("sodium")) {
			return this.openScreenButton(title, () -> new EffectConfigScreen(screen));
		}
		return this.openScreenButton(title, screenSupplier);
	}
}
