package corelinks.henry.hshopplus.shop;

public record StockSettings(boolean enabled, long initial, long target, long min, long max, boolean limitPurchases) {

    public long clamp(long value) {
        return Math.max(min, Math.min(max, value));
    }
}
