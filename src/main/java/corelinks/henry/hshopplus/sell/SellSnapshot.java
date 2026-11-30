package corelinks.henry.hshopplus.sell;

import java.util.Map;

public record SellSnapshot(Map<String, Double> unitPrices, Map<String, Integer> amounts, double total) {

    public SellSnapshot {
        unitPrices = Map.copyOf(unitPrices);
        amounts = Map.copyOf(amounts);
    }
}
