package dev.effect.client;

import dev.effect.EffectMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bookkeeping for FastQuit-style background world saves: single-player
 * servers that were told to keep saving after the client returned to the
 * menu. Shared by the disconnect hook (registration), the world-open hook
 * (wait before reopening) and the shutdown hooks (never exit mid-save).
 */
public final class BackgroundSaves {

    private static final Set<IntegratedServer> SAVING = ConcurrentHashMap.newKeySet();

    /** Upper bound for waiting on a background save when a world is reopened. */
    private static final long WAIT_LIMIT_NANOS = 60L * 1_000_000_000L;

    private BackgroundSaves() {
    }

    public static void register(IntegratedServer server) {
        SAVING.add(server);
        // FastQuit's default background priority: saving continues, but the
        // menu/next world get the CPU first.
        try {
            server.getRunningThread().setPriority(2);
        } catch (RuntimeException ignored) {
            // Thread may already be gone; joining later is still correct.
        }
    }

    public static boolean anySaving() {
        for (IntegratedServer server : SAVING) {
            if (!server.isShutdown()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Vanilla-style wait: render frames until every background save finishes.
     * Used when the player reopens a world — the same loop {@code disconnect}
     * would have run, just moved to open time.
     */
    public static void waitForAllRendering(Minecraft minecraft) {
        long deadline = System.nanoTime() + WAIT_LIMIT_NANOS;
        for (IntegratedServer server : SAVING) {
            try {
                while (!server.isShutdown()) {
                    if (System.nanoTime() > deadline) {
                        // A hung save must not freeze the client forever.
                        EffectMod.LOGGER.warn("[Effect] background save did not finish in time; continuing");
                        SAVING.clear();
                        return;
                    }
                    minecraft.renderFrame(false);
                }
            } catch (RuntimeException e) {
                EffectMod.LOGGER.warn("[Effect] background save wait failed: {}", e.toString());
            }
        }
        SAVING.clear();
    }

    /**
     * Blocking wait without rendering — used on shutdown/crash paths where
     * the frame loop is already going away. Mirrors FastQuit's exit().
     */
    public static void joinAll() {
        for (IntegratedServer server : SAVING) {
            try {
                server.getRunningThread().join();
            } catch (InterruptedException | RuntimeException ignored) {
                // Interrupted or already dead: nothing left to wait for.
            }
        }
        SAVING.clear();
    }
}
