package dev.effect.mixin.client;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Applies an optional additional FPS cap while a menu screen is open. */
@Mixin(Minecraft.class)
public abstract class InterfaceFpsLimitMixin {

    @Redirect(
            method = "run",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/platform/FramerateLimitTracker;getFramerateLimit()I"
            )
    )
    private int effect$limitInterfaceFps(FramerateLimitTracker tracker) {
        Minecraft minecraft = (Minecraft) (Object) this;
        int vanillaLimit = tracker.getFramerateLimit();
        int interfaceLimit = EffectConfig.get().effectiveInterfaceFpsLimit();
        if (interfaceLimit == 0 || minecraft.gui.screen() == null || interfaceLimit >= 260) {
            return vanillaLimit;
        }
        if (vanillaLimit <= 0 || vanillaLimit >= 260) {
            return interfaceLimit;
        }
        return Math.min(vanillaLimit, interfaceLimit);
    }
}
