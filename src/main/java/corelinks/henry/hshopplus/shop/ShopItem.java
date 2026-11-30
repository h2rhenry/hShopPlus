package corelinks.henry.hshopplus.shop;

import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.item.ItemSpec;

public record ShopItem(String id, String shopId, String displayName, EconomyKey economy, ItemSpec spec, String identity,
                       double baseBuy, double baseSell, double minBuy, double maxBuy, double minSell, double maxSell,
                       boolean dynamic, StockSettings stock) {

    public boolean buyable() {
        return baseBuy > 0.0;
    }

    public boolean sellable() {
        return baseSell > 0.0;
    }
}
