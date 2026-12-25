package dev.effect.mixin;

import dev.effect.EffectConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.Holder.Reference;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.timeline.Timeline;
import net.minecraft.world.timeline.Timelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

/**
 * Server-side, off by default ({@code sleepWarp} in config). While every sleeper is deep enough, time
 * advances gradually instead of snapping straight to the wake-up marker.
 * Vanilla leaps to {@code WAKE_UP_FROM_SLEEP} in one frame and wakes everyone;
 * this redirects that leap: {@link ServerClockManager#moveToTimeMarker} is
 * replaced with {@code addTicks(clock, STEP)} per frame — when one step
 * would overshoot the marker, the clock leaps to it exactly so the wake-up
 * lands on the correct tick. The wake-up and weather-reset calls are skipped
 * while the warp is in progress and run on the final frame.
 *
 * <p>Only the time acceleration is reproduced: the warp does not simulate
 * mob/block ticks per frame (that is the expensive "world-simulation" mode
 * SleepWarp exposes as a separate option, beyond what Effect does).</p>
 */
@Mixin(ServerLevel.class)
public abstract class SleepWarpMixin {

    /** Extra ticks of time per game tick while warping. */
    @Unique
    private static final int EFFECT_SLEEP_WARP_STEP = 50;

    @Shadow
    private SleepStatus sleepStatus;

    @Unique
    private boolean effect$sleepWarpActive(ServerLevel self) {
        EffectConfig cfg = EffectConfig.get();
        if (!cfg.sleepWarp) {
            return false;
        }
        int percentage = self.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.PLAYERS_SLEEPING_PERCENTAGE);
        // Re-derive the same gate vanilla uses for this frame so the
        // redirects below can decide without knowing control flow.
        return sleepStatus.areEnoughSleeping(percentage)
            && sleepStatus.areEnoughDeepSleeping(percentage, self.players());
    }

    @Unique
    private long effect$wakeMarkerTarget(ServerLevel self, long current) {
        Optional<Reference<Timeline>> dayOpt = self.registryAccess().get(Timelines.OVERWORLD_DAY);
        if (dayOpt.isEmpty()) {
            return -1L;
        }
        Optional<Integer> periodOpt = dayOpt.get().value().periodTicks();
        if (periodOpt.isEmpty()) {
            return -1L;
        }
        long period = periodOpt.get();
        if (current % period == 0L) {
            return current;
        }
        return (current / period + 1L) * period;
    }

    @Unique
    private boolean effect$isAtWakeMarker(ServerLevel self) {
        Optional<Holder<WorldClock>> defaultClock = self.dimensionType().defaultClock();
        if (defaultClock.isEmpty()) {
            return true;
        }
        long total = self.clockManager().getTotalTicks(defaultClock.get());
        long target = effect$wakeMarkerTarget(self, total);
        return target >= 0L && total >= target - 1;
    }

    @Redirect(
            method = "tick",
            require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/clock/ServerClockManager;moveToTimeMarker(Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceKey;)Z")
    )
    private boolean effect$warpAdvance(ServerClockManager clockManager, Holder<WorldClock> clock, ResourceKey<ClockTimeMarker> markerId) {
        ServerLevel self = (ServerLevel) (Object) this;
        if (!effect$sleepWarpActive(self)) {
            return clockManager.moveToTimeMarker(clock, markerId);
        }
        long current = clockManager.getTotalTicks(clock);
        long target = effect$wakeMarkerTarget(self, current);
        // No timeline info: fall back to the vanilla leap.
        if (target < 0L) {
            return clockManager.moveToTimeMarker(clock, markerId);
        }
        // If one step would overshoot the marker, land on it exactly.
        if (target - current <= EFFECT_SLEEP_WARP_STEP) {
            return clockManager.moveToTimeMarker(clock, markerId);
        }
        clockManager.addTicks(clock, EFFECT_SLEEP_WARP_STEP);
        return true;
    }

    @Inject(
            method = "wakeUpAllPlayers",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void effect$warpWake(CallbackInfo ci) {
        ServerLevel self = (ServerLevel) (Object) this;
        if (effect$sleepWarpActive(self) && !effect$isAtWakeMarker(self)) {
            // Warp in progress: skip the wake-up so everyone stays asleep
            // until the clock lands on the marker.
            ci.cancel();
        }
    }

    @Redirect(
            method = "tick",
            require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;resetWeatherCycle()V")
    )
    private void effect$warpWeather(ServerLevel self) {
        if (!effect$sleepWarpActive(self)) {
            self.resetWeatherCycle();
            return;
        }
        if (effect$isAtWakeMarker(self)) {
            self.resetWeatherCycle();
        }
    }
}
