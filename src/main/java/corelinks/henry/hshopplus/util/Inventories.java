package corelinks.henry.hshopplus.util;

import java.util.List;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class Inventories {

    private Inventories() {
    }

    public static boolean isEmpty(ItemStack stack) {
        return stack == null || stack.getType().isAir() || stack.getAmount() <= 0;
    }

    public static boolean canFit(PlayerInventory inventory, List<ItemStack> stacks) {
        ItemStack[] storage = inventory.getStorageContents();
        ItemStack[] slotItems = new ItemStack[storage.length];
        int[] slotAmounts = new int[storage.length];
        for (int i = 0; i < storage.length; i++) {
            if (!isEmpty(storage[i])) {
                slotItems[i] = storage[i];
                slotAmounts[i] = storage[i].getAmount();
            }
        }
        for (ItemStack stack : stacks) {
            int remaining = stack.getAmount();
            int max = stack.getMaxStackSize();
            for (int i = 0; i < slotItems.length && remaining > 0; i++) {
                if (slotItems[i] != null && slotItems[i].isSimilar(stack) && slotAmounts[i] < max) {
                    int moved = Math.min(remaining, max - slotAmounts[i]);
                    slotAmounts[i] += moved;
                    remaining -= moved;
                }
            }
            for (int i = 0; i < slotItems.length && remaining > 0; i++) {
                if (slotItems[i] == null) {
                    int moved = Math.min(remaining, max);
                    slotItems[i] = stack;
                    slotAmounts[i] = moved;
                    remaining -= moved;
                }
            }
            if (remaining > 0) {
                return false;
            }
        }
        return true;
    }

    public static int giveOrDrop(Player player, ItemStack stack) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(stack.clone());
        int dropped = 0;
        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            dropped += leftover.getAmount();
        }
        return dropped;
    }
}
