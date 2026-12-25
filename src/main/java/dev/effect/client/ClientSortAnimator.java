package dev.effect.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Client-side sort animation for container/inventory screens: while the R
 * key or the Sort button runs the client-side sort (PICKUP clicks sent to
 * the server), the old layout is captured and each non-empty region slot is
 * drawn sliding toward the slot the simulated ideal sort would put it in.
 * Vanilla item rendering is skipped for the whole sort region during the
 * animation; at its end the vanilla slots re-render the settled state.
 *
 * <p>The simulation mirrors the real sort: the same ordering (hover name,
 * then registry id, then stack count), the same region, and empty slots
 * sinking to the end. It is a flourish, not a state change — the real
 * clicks are sent immediately and the animation never blocks anything.</p>
 */
public final class ClientSortAnimator {

    /** Length of one sort animation, in nanoseconds. */
    public static final long DURATION_NANOS = 420_000_000L;

    private record Trajectory(ItemStack stack, int x0, int y0, int x1, int y1) {
    }

    private static Animation active;

    private static final class Entry {
        final ItemStack stack;
        final Slot slot;

        Entry(ItemStack stack, Slot slot) {
            this.stack = stack;
            this.slot = slot;
        }

        String sortKey() {
            String name = stack.getHoverName().getString();
            String id = builtInId(stack);
            return name + "\u0000" + id + "\u0000" + stack.getCount();
        }
    }

    private static final class Animation {
        final AbstractContainerScreen<?> screen;
        final long startNanos;
        final List<Trajectory> trajectories;
        final int[] regionSlots;

        Animation(AbstractContainerScreen<?> screen, long startNanos, List<Trajectory> trajectories, List<Integer> region) {
            this.screen = screen;
            this.startNanos = startNanos;
            this.trajectories = trajectories;
            this.regionSlots = new int[region.size()];
            for (int i = 0; i < region.size(); i++) {
                this.regionSlots[i] = region.get(i);
            }
        }

        boolean isRunning() {
            return System.nanoTime() - startNanos < DURATION_NANOS;
        }

        boolean isInRegion(int slotIndex) {
            for (int index : regionSlots) {
                if (index == slotIndex) {
                    return true;
                }
            }
            return false;
        }
    }

    private ClientSortAnimator() {
    }

    /**
     * Start the animation from the CURRENT slot contents. Called right before
     * the sort clicks are sent. No-op for screens with fewer than two
     * non-empty region slots or with no visible motion (already sorted).
     */
    public static void start(AbstractContainerScreen<?> screen, List<Integer> region) {
        try {
            List<Entry> entries = new ArrayList<>();
            for (int index : region) {
                Slot slot = screen.getMenu().getSlot(index);
                ItemStack stack = slot.getItem();
                if (!stack.isEmpty()) {
                    entries.add(new Entry(stack.copy(), slot));
                }
            }
            if (entries.size() < 2) {
                return;
            }
            entries.sort(Comparator.comparing(Entry::sortKey));

            List<Trajectory> trajectories = new ArrayList<>();
            boolean anyMotion = false;
            int target = 0;
            for (Entry entry : entries) {
                if (target >= region.size()) {
                    break;
                }
                Slot targetSlot = screen.getMenu().getSlot(region.get(target));
                if (entry.slot.x != targetSlot.x || entry.slot.y != targetSlot.y) {
                    anyMotion = true;
                }
                trajectories.add(new Trajectory(entry.stack, entry.slot.x, entry.slot.y, targetSlot.x, targetSlot.y));
                target++;
            }
            // Nothing to animate — keep the vanilla rendering untouched.
            if (!anyMotion) {
                return;
            }
            active = new Animation(screen, System.nanoTime(), trajectories, region);
        } catch (RuntimeException e) {
            // The animation is a flourish: never let it break sorting.
            active = null;
        }
    }

    private static String builtInId(ItemStack stack) {
        try {
            return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        } catch (RuntimeException e) {
            return stack.getItem().toString();
        }
    }

    /** True while the animation is active for this exact screen instance. */
    public static boolean activeFor(AbstractContainerScreen<?> screen) {
        Animation anim = active;
        if (anim == null || anim.screen != screen) {
            return false;
        }
        if (!anim.isRunning()) {
            active = null;
            return false;
        }
        return true;
    }

    /** True for the given region slot while the animation is running. */
    public static boolean isInRegion(int slotIndex) {
        Animation anim = active;
        return anim != null && anim.isInRegion(slotIndex);
    }

    /**
     * Draw the sliding stacks. Call inside the container screen's pose context
     * (same coordinate space as slot drawing). No-op once finished.
     */
    public static void drawIfActive(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
        Animation anim = active;
        if (anim == null || anim.screen != screen) {
            return;
        }
        long elapsed = System.nanoTime() - anim.startNanos;
        if (elapsed >= DURATION_NANOS) {
            active = null;
            return;
        }
        float t = elapsed / (float) DURATION_NANOS;
        // ease-out cubic: starts fast, settles gently at the target
        float eased = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        for (Trajectory trajectory : anim.trajectories) {
            int x = trajectory.x0 + Math.round((trajectory.x1 - trajectory.x0) * eased);
            int y = trajectory.y0 + Math.round((trajectory.y1 - trajectory.y0) * eased);
            graphics.item(trajectory.stack, x, y, 0);
            graphics.itemDecorations(screen.getFont(), trajectory.stack, x, y, null);
        }
    }

    /** Drop the animation instantly (e.g. when a screen closes). */
    public static void cancel() {
        active = null;
    }
}
