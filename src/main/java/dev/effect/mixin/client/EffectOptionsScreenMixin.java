package dev.effect.mixin.client;

import dev.effect.client.EffectConfigScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Supplier;

/** Opens Effect's combined vanilla/mod graphics screen from Video Settings. */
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
            )
    )
    private Button effect$openEffectGraphicsSettings(
            OptionsScreen screen, Component title, Supplier<Screen> screenSupplier
    ) {
        if (Component.translatable("options.video").equals(title)) {
            return this.openScreenButton(title, () -> new EffectConfigScreen(screen));
        }
        return this.openScreenButton(title, screenSupplier);
    }
}
