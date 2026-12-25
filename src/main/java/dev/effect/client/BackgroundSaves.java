package dev.effect.client;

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

    private BackgroundSaves() {
    }

    public static void register(IntegratedServer server) {
        SAVING.add(server);
        // FastQuit's default background priority: saving continues, but the
        // menu/next world get the CPU first.
        try {
            server.getRunningThread().setPriority(2);
        } catch (Throwable ignored) {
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
        for (IntegratedServer server : SAVING) {
            try {
                while (!server.isShutdown()) {
                    minecraft.renderFrame(false);
                }
            } catch (Throwable ignored) {
                // Never wedge the client on a misbehaving save.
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
            } catch (Throwable ignored) {
                // Interrupted or already dead: nothing left to wait for.
            }
        }
        SAVING.clear();
    }
}
