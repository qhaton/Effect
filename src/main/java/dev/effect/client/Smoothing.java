package dev.effect.client;

/**
 * Frame-rate independent easing. Each eased value moves toward its target by
 * a fraction derived from the real time that passed since the last update,
 * so an animation takes the same wall-clock time at 30, 60 or 144 FPS.
 *
 * <p>Usage: keep a {@code long} timestamp per eased value, call
 * {@link #secondsSince} and then {@link #factor}, and store {@link System#nanoTime()}
 * back. A timestamp of 0 means "never updated".</p>
 */
public final class Smoothing {

    /** Time constant of the fog and sky colour blend (about 0.08 per frame at 60 FPS). */
    public static final double TAU_COLOR = 0.2;
    /** Time constant of scroll and hover animations (about 0.3 per frame at 60 FPS). */
    public static final double TAU_UI = 0.05;
    /** Time constant of the settings list scroll (about 0.35 per frame at 60 FPS). */
    public static final double TAU_LIST = 0.035;

    private static final double DEFAULT_STEP_SECONDS = 1.0 / 60.0;
    /** Longer gaps (window dragged, game paused) are clamped so values do not jump. */
    private static final double MAX_STEP_SECONDS = 0.25;

    private Smoothing() {
    }

    /** Seconds since the last update, clamped. Returns a 60 FPS step on the first call. */
    public static double secondsSince(long lastNanos) {
        if (lastNanos == 0L) {
            return DEFAULT_STEP_SECONDS;
        }
        double dt = (System.nanoTime() - lastNanos) / 1.0e9;
        return Math.max(0.0, Math.min(dt, MAX_STEP_SECONDS));
    }

    /** Fraction of the remaining distance to cover in a step of {@code dtSeconds}. */
    public static float factor(double dtSeconds, double tauSeconds) {
        return (float) (1.0 - Math.exp(-dtSeconds / tauSeconds));
    }
}
