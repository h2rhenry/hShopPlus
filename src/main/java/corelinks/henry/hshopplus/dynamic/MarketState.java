package corelinks.henry.hshopplus.dynamic;

public record MarketState(String itemId, long stock, double ema, double multiplier, double baseBuyOverride,
                          double baseSellOverride, long windowPurchased, long windowSold, long totalPurchased,
                          long totalSold, long lastTransactionAt) {

    public static MarketState initial(String itemId, long stock) {
        return new MarketState(itemId, stock, 0.0, 1.0, Double.NaN, Double.NaN, 0, 0, 0, 0, 0);
    }

    public boolean hasBuyOverride() {
        return !Double.isNaN(baseBuyOverride);
    }

    public boolean hasSellOverride() {
        return !Double.isNaN(baseSellOverride);
    }

    public MarketState withStock(long newStock) {
        return new MarketState(itemId, newStock, ema, multiplier, baseBuyOverride, baseSellOverride, windowPurchased,
                windowSold, totalPurchased, totalSold, lastTransactionAt);
    }

    public MarketState withCalculation(double newEma, double newMultiplier) {
        return new MarketState(itemId, stock, newEma, newMultiplier, baseBuyOverride, baseSellOverride,
                windowPurchased, windowSold, totalPurchased, totalSold, lastTransactionAt);
    }

    public MarketState withOverrides(double buy, double sell) {
        return new MarketState(itemId, stock, ema, multiplier, buy, sell, windowPurchased, windowSold,
                totalPurchased, totalSold, lastTransactionAt);
    }

    public MarketState withWindowReset() {
        return new MarketState(itemId, stock, ema, multiplier, baseBuyOverride, baseSellOverride, 0, 0,
                totalPurchased, totalSold, lastTransactionAt);
    }

    public MarketState withPurchase(long quantity, long impact, long newStock, long now) {
        return new MarketState(itemId, newStock, ema, multiplier, baseBuyOverride, baseSellOverride,
                windowPurchased + impact, windowSold, totalPurchased + quantity, totalSold, now);
    }

    public MarketState withSale(long quantity, long impact, long newStock, long now) {
        return new MarketState(itemId, newStock, ema, multiplier, baseBuyOverride, baseSellOverride,
                windowPurchased, windowSold + impact, totalPurchased, totalSold + quantity, now);
    }

    public MarketState reset(long initialStock) {
        return new MarketState(itemId, initialStock, 0.0, 1.0, Double.NaN, Double.NaN, 0, 0, totalPurchased,
                totalSold, lastTransactionAt);
    }
}
