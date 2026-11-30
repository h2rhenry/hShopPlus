package corelinks.henry.hshopplus.shop;

import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.item.ItemSpec;
import java.util.List;

public record ShopMenuDefinition(String id, String title, int size, String parent, String permission,
                                 EconomyKey economy, List<Integer> contentSlots, List<String> itemIds,
                                 List<ButtonDefinition> buttons, ItemSpec fill) {

    public ShopMenuDefinition {
        contentSlots = List.copyOf(contentSlots);
        itemIds = List.copyOf(itemIds);
        buttons = List.copyOf(buttons);
    }

    public int pageSize() {
        return Math.max(1, contentSlots.size());
    }

    public int pageCount() {
        return Math.max(1, (itemIds.size() + pageSize() - 1) / pageSize());
    }
}
