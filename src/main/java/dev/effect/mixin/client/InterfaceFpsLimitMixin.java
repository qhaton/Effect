package dev.effect.mixin.client;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hard-caps menu FPS at {@link EffectConfig#INTERFACE_FPS_LIMIT} while a
 * screen is open — the old tunable was removed on request.
 *
 * <p>Injected at the return of the limit getter itself instead of redirecting
 * a call site: Minecraft 26.2 reads the limit in {@code renderFrame}, and a
 * getter-level hook keeps working wherever the frame loop consumes it.
 */
@Mixin(FramerateLimitTracker.class)
public abstract class InterfaceFpsLimitMixin {

    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
    private void effect$limitInterfaceFps(CallbackInfoReturnable<Integer> cir) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.gui.screen() == null) {
            return;
        }
        int interfaceLimit = EffectConfig.get().interfaceFpsLimit;
        int vanillaLimit = cir.getReturnValueI();
        if (vanillaLimit <= 0 || vanillaLimit >= 260 || vanillaLimit > interfaceLimit) {
            cir.setReturnValue(interfaceLimit);
        }
    }
}
