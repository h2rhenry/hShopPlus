package corelinks.henry.hshopplus.sell;

import corelinks.henry.hshopplus.util.Inventories;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class InventorySellSource implements SellSource {

    private final Inventory inventory;
    private final IntPredicate slots;
    private final Predicate<ItemStack> filter;
    private final int maxAmount;

    public InventorySellSource(Inventory inventory, IntPredicate slots, Predicate<ItemStack> filter, int maxAmount) {
        this.inventory = inventory;
        this.slots = slots;
        this.filter = filter;
        this.maxAmount = maxAmount;
    }

    @Override
    public List<SourceEntry> entries() {
        List<SourceEntry> entries = new ArrayList<>();
        int remaining = maxAmount;
        for (int slot = 0; slot < inventory.getSize() && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!slots.test(slot) || Inventories.isEmpty(stack) || !filter.test(stack)) {
                continue;
            }
            int take = Math.min(stack.getAmount(), remaining);
            ItemStack copy = stack.clone();
            copy.setAmount(take);
            entries.add(new SourceEntry(slot, copy));
            remaining -= take;
        }
        return entries;
    }

    @Override
    public boolean take(List<SourceEntry> entries) {
        for (SourceEntry entry : entries) {
            ItemStack current = inventory.getItem(entry.slot());
            if (Inventories.isEmpty(current) || !current.isSimilar(entry.stack()) || current.getAmount() < entry.amount()) {
                return false;
            }
        }
        for (SourceEntry entry : entries) {
            ItemStack current = inventory.getItem(entry.slot());
            int left = current.getAmount() - entry.amount();
            if (left <= 0) {
                inventory.setItem(entry.slot(), null);
            } else {
                current.setAmount(left);
                inventory.setItem(entry.slot(), current);
            }
        }
        return true;
    }

    @Override
    public void restore(Player player, List<SourceEntry> entries) {
        for (SourceEntry entry : entries) {
            ItemStack current = inventory.getItem(entry.slot());
            if (Inventories.isEmpty(current)) {
                inventory.setItem(entry.slot(), entry.stack().clone());
            } else if (current.isSimilar(entry.stack()) && current.getAmount() + entry.amount() <= current.getMaxStackSize()) {
                current.setAmount(current.getAmount() + entry.amount());
                inventory.setItem(entry.slot(), current);
            } else {
                Inventories.giveOrDrop(player, entry.stack());
            }
        }
    }
}
