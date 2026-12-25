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
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

/**
 * Server-side, off by default ({@code sleepWarp} in the config).
 *
 * <p>Vanilla jumps the clock straight to the next wake-up marker in one tick
 * and wakes everybody. While every sleeper is in deep sleep, this mixin walks
 * the clock forward in fixed steps instead, and holds the wake-up until the
 * clock reaches the marker. Only the clock moves: mobs and blocks still tick
 * normally, so the cost per tick does not change.</p>
 *
 * <p>Implementation: three hooks. The marker jump in {@code tick} becomes a
 * fixed step; the wake-up is cancelled while the marker has not been reached;
 * the weather reset runs only on the final tick.</p>
 */
@Mixin(ServerLevel.class)
public abstract class SleepWarpMixin {

    /** Clock ticks added per server tick while warping. */
    @Unique
    private static final int EFFECT_WARP_STEP_TICKS = 50;

    @Shadow
    private SleepStatus sleepStatus;

    /** True when the warp gate is open this tick: sleep threshold reached and everyone deep asleep. */
    @Unique
    private boolean effect$warpGateOpen(ServerLevel level) {
        if (!EffectConfig.get().sleepWarp) {
            return false;
        }
        int percentage = level.getGameRules().get(
                net.minecraft.world.level.gamerules.GameRules.PLAYERS_SLEEPING_PERCENTAGE);
        return this.sleepStatus.areEnoughSleeping(percentage)
                && this.sleepStatus.areEnoughDeepSleeping(percentage, level.players());
    }

    /** The next day-cycle boundary at or after {@code now}, or -1 if the timeline is unknown. */
    @Unique
    private static long effect$nextBoundary(ServerLevel level, long now) {
        Optional<Reference<Timeline>> day = level.registryAccess().get(Timelines.OVERWORLD_DAY);
        if (day.isEmpty()) {
            return -1L;
        }
        Optional<Integer> period = day.get().value().periodTicks();
        if (period.isEmpty()) {
            return -1L;
        }
        long length = period.get();
        long remainder = now % length;
        return remainder == 0L ? now : now - remainder + length;
    }

    /** True once the clock is within one step of the boundary (or the boundary cannot be computed). */
    @Unique
    private static boolean effect$boundaryReached(ServerLevel level) {
        Optional<Holder<WorldClock>> clock = level.dimensionType().defaultClock();
        if (clock.isEmpty()) {
            return true;
        }
        long now = level.clockManager().getTotalTicks(clock.get());
        long boundary = effect$nextBoundary(level, now);
        return boundary < 0L || now >= boundary - 1;
    }

    @Redirect(
            method = "tick",
            require = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/clock/ServerClockManager;moveToTimeMarker(Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceKey;)Z")
    )
    private boolean effect$stepClockDuringWarp(ServerClockManager clocks, Holder<WorldClock> clock,
                                               ResourceKey<ClockTimeMarker> marker) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (!effect$warpGateOpen(level)) {
            return clocks.moveToTimeMarker(clock, marker);
        }
        long now = clocks.getTotalTicks(clock);
        long boundary = effect$nextBoundary(level, now);
        if (boundary < 0L || boundary - now <= EFFECT_WARP_STEP_TICKS) {
            // Last step: land on the marker exactly so the wake-up uses the right tick.
            return clocks.moveToTimeMarker(clock, marker);
        }
        clocks.addTicks(clock, EFFECT_WARP_STEP_TICKS);
        return true;
    }

    @Inject(method = "wakeUpAllPlayers", at = @At("HEAD"), cancellable = true, require = 0)
    private void effect$holdWakeUpDuringWarp(CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (effect$warpGateOpen(level) && !effect$boundaryReached(level)) {
            ci.cancel();
        }
    }

    @Redirect(
            method = "tick",
            require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;resetWeatherCycle()V")
    )
    private void effect$resetWeatherOnFinalStep(ServerLevel level) {
        if (!effect$warpGateOpen(level) || effect$boundaryReached(level)) {
            level.resetWeatherCycle();
        }
    }
}
