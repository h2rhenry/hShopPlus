package corelinks.henry.hshopplus.sell;

import corelinks.henry.hshopplus.economy.EconomyKey;
import java.util.List;

public record SellPreview(List<SellLine> lines, int unsellableItems, double total, SellSnapshot snapshot,
                          EconomyKey key) {

    public int sellableItems() {
        int count = 0;
        for (SellLine line : lines) {
            count += line.amount();
        }
        return count;
    }
}
