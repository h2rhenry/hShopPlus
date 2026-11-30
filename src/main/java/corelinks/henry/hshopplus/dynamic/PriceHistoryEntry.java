package corelinks.henry.hshopplus.dynamic;

public record PriceHistoryEntry(String itemId, double previousBuy, double newBuy, double previousSell, double newSell,
                                double multiplier, long stock, long supply, long demand, double demandIndicator,
                                long timestamp) {
}
