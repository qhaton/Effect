package dev.effect.client;

import dev.effect.EffectConfig;
import dev.effect.EffectMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-side container sorting in the style of the "Client Sort" mod:
 * pressing the sort key while a container screen is open re-arranges the
 * slots by sending the same PICKUP click packets a player would send
 * (pick A, pick B, pick A = swap), so the server sees legitimate clicks and
 * vanilla servers accept everything. Regions: the container's own slots
 * (chest/furnace/...), or the 27 main inventory slots when no container is
 * open. The hotbar, armor, crafting and offhand slots are left alone.
 *
 * <p>The sort runs as a session that is advanced a few clicks per client
 * tick (see {@link #tick}), so a large container does not send hundreds of
 * packets in one frame. The session ends when it is sorted, when the click
 * limit is reached, or when the screen changes.</p>
 *
 * <p>Ordering: item display name, then registry id; empty slots sink to the
 * end. PICKUP clicks merge same-item stacks when they meet, which is
 * exactly the behaviour real sorting mods show.</p>
 */
public final class ClientSort {

    /** Clicks performed per client tick: keeps the packet rate low on remote servers. */
    private static final int CLICKS_PER_TICK = 8;
    private static final int MAX_CLICKS = 600;
    private static final int MAX_PASSES = 4;

    private static Session active;

    private ClientSort() {
    }

    /** Start sorting the open container. Does nothing while a sort is already running. */
    public static void sortOpenScreen(Minecraft minecraft) {
        if (!EffectConfig.get().clientSort || active != null) {
            return;
        }
        Screen current = minecraft.gui.screen();
        if (!(current instanceof AbstractContainerScreen<?> screen)
                || screen instanceof CreativeModeInventoryScreen) {
            return;
        }
        Player player = minecraft.player;
        if (player == null || minecraft.gameMode == null) {
            return;
        }
        AbstractContainerMenu menu = screen.getMenu();
        if (!menu.getCarried().isEmpty()) {
            player.sendOverlayMessage(Component.translatable("effect.sort.holding"));
            return;
        }
        List<Integer> region = sortRegion(menu);
        if (region.size() < 2) {
            return;
        }
        ClientSortAnimator.start(screen, region);
        active = new Session(screen, menu, region);
    }

    /** Called once per client tick: performs a bounded number of clicks of the running sort. */
    public static void tick(Minecraft minecraft) {
        Session session = active;
        if (session == null) {
            return;
        }
        if (!session.isStillValid(minecraft)) {
            active = null;
            return;
        }
        int budget = CLICKS_PER_TICK;
        while (budget > 0) {
            if (session.clicks >= MAX_CLICKS) {
                finish(session, minecraft);
                return;
            }
            if (session.i >= session.region.size() - 1) {
                if (!session.changed || session.passes >= MAX_PASSES) {
                    finish(session, minecraft);
                    return;
                }
                session.startPass();
            }
            int before = session.clicks;
            session.step(minecraft);
            // Every step costs at least one unit of budget, even without clicks.
            budget -= Math.max(1, session.clicks - before);
        }
    }

    private static void finish(Session session, Minecraft minecraft) {
        active = null;
        EffectMod.LOGGER.debug("[Effect] sorted {} slots with {} clicks", session.region.size(), session.clicks);
        if (session.clicks > 0 && minecraft.player != null) {
            minecraft.player.sendOverlayMessage(Component.translatable("effect.sort.done", session.region.size()));
        }
    }

    /** Container slots (before the player's inventory slots), or main inv 9..35. */
    private static List<Integer> sortRegion(AbstractContainerMenu menu) {
        List<Integer> region = new ArrayList<>();
        if (menu instanceof InventoryMenu) {
            for (int slot = 9; slot <= 35; slot++) {
                region.add(slot);
            }
            return region;
        }
        List<Slot> slots = menu.slots;
        int firstPlayerSlot = slots.size();
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).container instanceof Inventory) {
                firstPlayerSlot = i;
                break;
            }
        }
        if (firstPlayerSlot >= 1) {
            for (int slot = 0; slot < firstPlayerSlot; slot++) {
                region.add(slot);
            }
        }
        return region;
    }

    /** Click A (pick up), click B (swap / merge), click A (put the rest down). */
    private static int swap(AbstractContainerMenu menu, Minecraft minecraft, int a, int b) {
        Player player = minecraft.player;
        int clicks = 0;
        click(menu, minecraft, a, player);
        clicks++;
        click(menu, minecraft, b, player);
        clicks++;
        // Only needed when the two stacks MERGED (same item): the remainder
        // still sits on the cursor. A clean swap leaves nothing carried, and
        // an extra PICKUP on an empty source slot is a harmless no-op.
        if (!menu.getCarried().isEmpty()) {
            click(menu, minecraft, a, player);
            clicks++;
        }
        return clicks;
    }

    private static void click(AbstractContainerMenu menu, Minecraft minecraft, int slot, Player player) {
        if (slot < menu.slots.size()) {
            minecraft.gameMode.handleContainerInput(menu.containerId, slot, 0, ContainerInput.PICKUP, player);
        }
    }

    private static String order(ItemStack stack) {
        String name = stack.getHoverName().getString();
        return name + "\u0000" + builtInId(stack) + "\u0000" + stack.getCount();
    }

    private static String builtInId(ItemStack stack) {
        try {
            return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        } catch (RuntimeException e) {
            return stack.getItem().toString();
        }
    }

    /** One running sort. {@code i} is the position in {@code region} being filled next. */
    private static final class Session {
        final AbstractContainerScreen<?> screen;
        final AbstractContainerMenu menu;
        final List<Integer> region;
        int passes;
        int clicks;
        boolean changed;
        int i;

        Session(AbstractContainerScreen<?> screen, AbstractContainerMenu menu, List<Integer> region) {
            this.screen = screen;
            this.menu = menu;
            this.region = region;
            startPass();
        }

        boolean isStillValid(Minecraft minecraft) {
            return minecraft.gui.screen() == screen
                    && minecraft.player != null
                    && minecraft.gameMode != null
                    && screen.getMenu() == menu;
        }

        void startPass() {
            passes++;
            changed = false;
            i = 0;
        }

        /** One outer step of the selection sort: put the smallest remaining stack at position {@code i}. */
        void step(Minecraft minecraft) {
            int pos = i++;
            int target = region.get(pos);
            // Track the SLOT index of the current minimum, not the position in region.
            int minSlot = target;
            ItemStack minStack = menu.getSlot(target).getItem();
            for (int j = pos + 1; j < region.size(); j++) {
                int candidateSlot = region.get(j);
                ItemStack candidate = menu.getSlot(candidateSlot).getItem();
                if (candidate.isEmpty()) {
                    continue;
                }
                if (minStack.isEmpty() || order(candidate).compareTo(order(minStack)) < 0) {
                    minSlot = candidateSlot;
                    minStack = candidate;
                }
            }
            if (minSlot == target || minStack.isEmpty()) {
                return;
            }
            clicks += swap(menu, minecraft, target, minSlot);
            changed = true;
        }
    }
}
