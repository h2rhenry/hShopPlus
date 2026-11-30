package corelinks.henry.hshopplus.integration;

import corelinks.henry.hshopplus.config.DynamicSettings;
import corelinks.henry.hshopplus.dynamic.DynamicEconomyEngine;
import corelinks.henry.hshopplus.dynamic.PriceManager;
import corelinks.henry.hshopplus.dynamic.PriceQuote;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.util.Numbers;
import java.util.Optional;
import java.util.function.Supplier;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public final class ShopPlaceholderExpansion extends PlaceholderExpansion {

    private final Plugin plugin;
    private final Supplier<ShopCatalog> catalog;
    private final PriceManager prices;
    private final Supplier<DynamicSettings> dynamic;
    private final DynamicEconomyEngine engine;

    public ShopPlaceholderExpansion(Plugin plugin, Supplier<ShopCatalog> catalog, PriceManager prices,
                                    Supplier<DynamicSettings> dynamic, DynamicEconomyEngine engine) {
        this.plugin = plugin;
        this.catalog = catalog;
        this.prices = prices;
        this.dynamic = dynamic;
        this.engine = engine;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "hshopplus";
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", plugin.getPluginMeta().getAuthors());
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (params.equalsIgnoreCase("dynamic_enabled")) {
            return String.valueOf(dynamic.get().enabled());
        }
        if (params.equalsIgnoreCase("next_update")) {
            return dynamic.get().enabled() ? Numbers.duration(engine.nextUpdateAt() - System.currentTimeMillis()) : "disabled";
        }
        for (String prefix : new String[]{"buy_price_", "sell_price_", "base_buy_", "base_sell_", "stock_", "multiplier_",
                "price_change_"}) {
            if (params.regionMatches(true, 0, prefix, 0, prefix.length())) {
                return resolve(prefix, params.substring(prefix.length()));
            }
        }
        return null;
    }

    private String resolve(String prefix, String key) {
        Optional<ShopItem> found = catalog.get().find(key);
        if (found.isEmpty()) {
            return "";
        }
        ShopItem item = found.get();
        PriceQuote quote = prices.quote(item);
        return switch (prefix) {
            case "buy_price_" -> Numbers.plain(quote.buy(), 2);
            case "sell_price_" -> Numbers.plain(quote.sell(), 2);
            case "base_buy_" -> Numbers.plain(quote.baseBuy(), 2);
            case "base_sell_" -> Numbers.plain(quote.baseSell(), 2);
            case "stock_" -> String.valueOf(quote.stock());
            case "multiplier_" -> Numbers.plain(quote.multiplier(), 4);
            default -> Numbers.percent(quote.multiplier());
        };
    }
}
