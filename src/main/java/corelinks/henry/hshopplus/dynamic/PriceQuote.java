package corelinks.henry.hshopplus.dynamic;

public record PriceQuote(String itemId, double baseBuy, double baseSell, double buy, double sell, double minBuy,
                         double maxBuy, double minSell, double maxSell, double multiplier, long stock,
                         boolean dynamicActive) {
}
