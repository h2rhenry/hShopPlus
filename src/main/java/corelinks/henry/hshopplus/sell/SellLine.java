package corelinks.henry.hshopplus.sell;

import corelinks.henry.hshopplus.shop.ShopItem;
import java.util.List;

public record SellLine(ShopItem item, int amount, double unitPrice, double total, List<SourceEntry> entries) {
}
