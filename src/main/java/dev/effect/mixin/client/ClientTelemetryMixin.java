package dev.effect.mixin.client;

import net.minecraft.client.telemetry.ClientTelemetryManager;
import net.minecraft.client.telemetry.TelemetryEventSender;
import net.minecraft.client.telemetry.TelemetryLogManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Disables vanilla client telemetry transmission and its local event logs. */
@Mixin(ClientTelemetryManager.class)
public abstract class ClientTelemetryMixin {

    @Inject(method = "createEventSender", at = @At("HEAD"), cancellable = true)
    private void effect$disableTelemetrySender(CallbackInfoReturnable<TelemetryEventSender> cir) {
        cir.setReturnValue(TelemetryEventSender.DISABLED);
    }

    @Redirect(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/telemetry/TelemetryLogManager;open(Ljava/nio/file/Path;)Ljava/util/concurrent/CompletableFuture;"
            )
    )
    private CompletableFuture<Optional<TelemetryLogManager>> effect$disableTelemetryLogs(Path root) {
        return CompletableFuture.completedFuture(Optional.<TelemetryLogManager>empty());
    }
}
