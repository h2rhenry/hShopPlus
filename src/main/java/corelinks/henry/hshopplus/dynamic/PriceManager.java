package corelinks.henry.hshopplus.dynamic;

import corelinks.henry.hshopplus.config.DynamicSettings;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.util.Numbers;
import java.util.function.Supplier;

public final class PriceManager {

    private final MarketStateStore states;
    private final Supplier<DynamicSettings> settings;
    private final EconomyRegistry economy;

    public PriceManager(MarketStateStore states, Supplier<DynamicSettings> settings, EconomyRegistry economy) {
        this.states = states;
        this.settings = settings;
        this.economy = economy;
    }

    public PriceQuote quote(ShopItem item) {
        return quote(item, states.get(item.id()));
    }

    public PriceQuote quote(ShopItem item, MarketState state) {
        DynamicSettings current = settings.get();
        DynamicSettings.Calculation calculation = current.calculation();
        double baseBuy = state != null && state.hasBuyOverride() ? state.baseBuyOverride() : item.baseBuy();
        double baseSell = state != null && state.hasSellOverride() ? state.baseSellOverride() : item.baseSell();
        boolean active = current.enabled() && item.dynamic() && state != null;
        double multiplier = active ? Numbers.finite(state.multiplier(), 1.0) : 1.0;
        int digits = economy.fractionDigits(item.economy());
        double minBuy = Double.isNaN(item.minBuy()) ? baseBuy * calculation.minMultiplier() : item.minBuy();
        double maxBuy = Double.isNaN(item.maxBuy()) ? baseBuy * calculation.maxMultiplier() : item.maxBuy();
        double minSell = Double.isNaN(item.minSell()) ? baseSell * calculation.minMultiplier() : item.minSell();
        double maxSell = Double.isNaN(item.maxSell()) ? baseSell * calculation.maxMultiplier() : item.maxSell();
        double buy = price(baseBuy, multiplier, active, minBuy, maxBuy, digits);
        double sell = price(baseSell, multiplier, active, minSell, maxSell, digits);
        if (buy > 0.0 && sell > buy) {
            sell = buy;
        }
        long stock = state == null ? 0L : state.stock();
        return new PriceQuote(item.id(), baseBuy, baseSell, buy, sell, minBuy, maxBuy, minSell, maxSell, multiplier,
                stock, active);
    }

    public double total(double unitPrice, long quantity, int digits) {
        return Numbers.round(unitPrice * quantity, digits);
    }

    private static double price(double base, double multiplier, boolean active, double min, double max, int digits) {
        if (!(base > 0.0) || !Double.isFinite(base)) {
            return 0.0;
        }
        double value = active ? Numbers.clamp(base * multiplier, Math.min(min, max), Math.max(min, max)) : base;
        double rounded = Numbers.round(value, digits);
        return Math.max(rounded, Numbers.smallestUnit(digits));
    }
}
