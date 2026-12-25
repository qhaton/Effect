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
 * <p>Ordering: item display name, then registry id; empty slots sink to the
 * end. PICKUP clicks merge same-item stacks when they meet, which is
 * exactly the behaviour real sorting mods show.
 */
public final class ClientSort {

    private static final int MAX_CLICKS = 600;

    private ClientSort() {
    }

    public static void sortOpenScreen(Minecraft minecraft) {
        if (!EffectConfig.get().clientSort) {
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
            player.sendOverlayMessage(Component.literal("[Effect] Put the held stack down first"));
            return;
        }
        List<Integer> region = sortRegion(menu);
        if (region.size() < 2) {
            return;
        }
        dev.effect.client.ClientSortAnimator.start(screen, region);
        int clicks = 0;
        boolean changed = true;
        int passes = 0;
        // Live adaptive passes: PICKUP may merge stacks instead of swapping,
        // so keep going until a full pass makes no click at all.
        while (changed && passes < 4 && clicks < MAX_CLICKS) {
            changed = false;
            passes++;
            for (int i = 0; i < region.size() - 1 && clicks < MAX_CLICKS; i++) {
                int minIndex = i;
                ItemStack minStack = menu.getSlot(region.get(i)).getItem();
                for (int j = i + 1; j < region.size(); j++) {
                    ItemStack candidate = menu.getSlot(region.get(j)).getItem();
                    if (candidate.isEmpty()) {
                        continue;
                    }
                    if (minStack.isEmpty() || order(candidate).compareTo(order(minStack)) < 0) {
                        minIndex = region.get(j);
                        minStack = candidate;
                    }
                }
                if (minIndex == region.get(i) || minStack.isEmpty()) {
                    continue;
                }
                clicks += swap(menu, minecraft, region.get(i), minIndex);
                changed = true;
            }
        }
        EffectMod.LOGGER.debug("[Effect] sorted {} slots with {} clicks", region.size(), clicks);
        if (clicks > 0) {
            player.sendOverlayMessage(Component.literal("[Effect] Sorted " + region.size() + " slots"));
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
}
