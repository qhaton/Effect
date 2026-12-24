package dev.effect.mixin.client;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes vanilla's telemetry availability checks fail closed as well. */
@Mixin(Minecraft.class)
public abstract class MinecraftTelemetryMixin {

    @Inject(method = "allowsTelemetry", at = @At("HEAD"), cancellable = true)
    private void effect$disallowTelemetry(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
