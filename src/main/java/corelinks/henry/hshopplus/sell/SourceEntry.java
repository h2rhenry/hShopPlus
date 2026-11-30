package corelinks.henry.hshopplus.sell;

import org.bukkit.inventory.ItemStack;

public record SourceEntry(int slot, ItemStack stack) {

    public int amount() {
        return stack.getAmount();
    }
}
