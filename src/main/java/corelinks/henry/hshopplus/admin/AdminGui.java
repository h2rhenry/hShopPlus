package corelinks.henry.hshopplus.admin;

import corelinks.henry.hshopplus.admin.AdminHolder.View;
import corelinks.henry.hshopplus.config.DynamicSettings;
import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.dynamic.DynamicEconomyEngine;
import corelinks.henry.hshopplus.dynamic.MarketHistoryService;
import corelinks.henry.hshopplus.dynamic.PriceHistoryEntry;
import corelinks.henry.hshopplus.dynamic.PriceManager;
import corelinks.henry.hshopplus.dynamic.PriceQuote;
import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.item.ItemService;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.util.Numbers;
import corelinks.henry.hshopplus.util.Text;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

public final class AdminGui {

    private static final int MARKET_PAGE_SIZE = 45;
    private static final int[] STOCK_STEPS = {-1000, -100, -10, 10, 100, 1000};
    private static final int[] STOCK_SLOTS = {10, 11, 12, 14, 15, 16};

    private final Plugin plugin;
    private final Supplier<ShopCatalog> catalog;
    private final PriceManager prices;
    private final ItemService items;
    private final MarketHistoryService history;
    private final DynamicEconomyEngine engine;
    private final EconomyRegistry economy;
    private final Supplier<DynamicSettings> dynamic;
    private final Messages messages;

    public AdminGui(Plugin plugin, Supplier<ShopCatalog> catalog, PriceManager prices, ItemService items,
                    MarketHistoryService history, DynamicEconomyEngine engine, EconomyRegistry economy,
                    Supplier<DynamicSettings> dynamic, Messages messages) {
        this.plugin = plugin;
        this.catalog = catalog;
        this.prices = prices;
        this.items = items;
        this.history = history;
        this.engine = engine;
        this.economy = economy;
        this.dynamic = dynamic;
        this.messages = messages;
    }

    public static int[] stockSteps() {
        return STOCK_STEPS.clone();
    }

    public static int[] stockSlots() {
        return STOCK_SLOTS.clone();
    }

    public void open(Player player, View view, int page, String itemId) {
        AdminHolder holder = new AdminHolder(view, page, itemId);
        Inventory inventory = Bukkit.createInventory(holder, view.size(),
                Text.colorize(messages.raw("admin-gui.title", Text.vars("view", messages.raw("admin-gui.view." + view.name().toLowerCase())))));
        holder.attach(inventory);
        switch (view) {
            case OVERVIEW -> renderOverview(inventory);
            case MARKET -> renderMarket(holder, inventory);
            case ITEM -> renderItem(holder, inventory);
            case HISTORY -> renderHistory(player, holder, inventory);
            case SETTINGS -> renderSettings(inventory);
        }
        player.openInventory(inventory);
    }

    public void refresh(Player player, AdminHolder holder) {
        open(player, holder.view(), holder.page(), holder.itemId());
    }

    private void renderOverview(Inventory inventory) {
        ShopCatalog current = catalog.get();
        DynamicSettings settings = dynamic.get();
        inventory.setItem(4, icon(Material.BOOK, "admin-gui.status", List.of(
                line("admin-gui.line-items", "count", String.valueOf(current.items().size())),
                line("admin-gui.line-dynamic", "state", String.valueOf(settings.enabled())),
                line("admin-gui.line-next", "time", Numbers.duration(engine.nextUpdateAt() - System.currentTimeMillis())),
                line("admin-gui.line-providers", "list", providers()))));
        inventory.setItem(10, icon(Material.EMERALD, "admin-gui.market", List.of()));
        inventory.setItem(12, icon(Material.COMPARATOR, "admin-gui.settings", List.of()));
        inventory.setItem(14, icon(Material.CHEST, "admin-gui.backup", List.of()));
        inventory.setItem(16, icon(Material.CLOCK, "admin-gui.update-now", List.of()));
    }

    private void renderMarket(AdminHolder holder, Inventory inventory) {
        List<ShopItem> sorted = new ArrayList<>(catalog.get().items());
        sorted.sort(Comparator.comparing(ShopItem::id));
        int pages = Math.max(1, (sorted.size() + MARKET_PAGE_SIZE - 1) / MARKET_PAGE_SIZE);
        int page = Math.max(0, Math.min(holder.page(), pages - 1));
        for (int i = 0; i < MARKET_PAGE_SIZE; i++) {
            int index = page * MARKET_PAGE_SIZE + i;
            if (index >= sorted.size()) {
                break;
            }
            ShopItem item = sorted.get(index);
            ItemStack stack = items.icon(item).orElseGet(() -> new ItemStack(Material.BARRIER));
            decorate(stack, item.displayName(), itemLore(item));
            inventory.setItem(i, stack);
            holder.slotItems().put(i, item.id());
        }
        if (page > 0) {
            inventory.setItem(45, icon(Material.ARROW, "admin-gui.previous", List.of()));
        }
        inventory.setItem(49, icon(Material.BARRIER, "admin-gui.back", List.of()));
        if (page < pages - 1) {
            inventory.setItem(53, icon(Material.ARROW, "admin-gui.next", List.of()));
        }
    }

    private void renderItem(AdminHolder holder, Inventory inventory) {
        Optional<ShopItem> item = catalog.get().item(holder.itemId());
        if (item.isEmpty()) {
            inventory.setItem(31, icon(Material.BARRIER, "admin-gui.back", List.of()));
            return;
        }
        ItemStack stack = items.icon(item.get()).orElseGet(() -> new ItemStack(Material.BARRIER));
        decorate(stack, item.get().displayName(), itemLore(item.get()));
        inventory.setItem(4, stack);
        for (int i = 0; i < STOCK_STEPS.length; i++) {
            inventory.setItem(STOCK_SLOTS[i], icon(STOCK_STEPS[i] > 0 ? Material.LIME_DYE : Material.RED_DYE,
                    "admin-gui.stock-adjust", List.of(), "delta", (STOCK_STEPS[i] > 0 ? "+" : "") + STOCK_STEPS[i]));
        }
        inventory.setItem(13, icon(Material.BARREL, "admin-gui.stock-current", List.of(),
                "stock", String.valueOf(prices.quote(item.get()).stock())));
        inventory.setItem(20, icon(Material.TNT, "admin-gui.reset-item", List.of()));
        inventory.setItem(22, icon(Material.WRITABLE_BOOK, "admin-gui.history", List.of()));
        inventory.setItem(31, icon(Material.BARRIER, "admin-gui.back", List.of()));
    }

    private void renderHistory(Player player, AdminHolder holder, Inventory inventory) {
        inventory.setItem(49, icon(Material.BARRIER, "admin-gui.back", List.of()));
        Optional<ShopItem> item = catalog.get().item(holder.itemId());
        if (item.isEmpty()) {
            return;
        }
        EconomyKey key = item.get().economy();
        history.priceHistory(item.get().id(), 45).thenAccept(entries -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.getOpenInventory().getTopInventory() != inventory) {
                return;
            }
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm");
            for (int i = 0; i < entries.size(); i++) {
                PriceHistoryEntry entry = entries.get(i);
                inventory.setItem(i, icon(Material.PAPER, "admin-gui.history-entry", List.of(
                        line("admin-gui.history-prices", "old_buy", economy.format(key, entry.previousBuy()),
                                "new_buy", economy.format(key, entry.newBuy()), "old_sell", economy.format(key, entry.previousSell()),
                                "new_sell", economy.format(key, entry.newSell())),
                        line("admin-gui.history-market", "multiplier", Numbers.plain(entry.multiplier(), 3),
                                "stock", String.valueOf(entry.stock()), "supply", String.valueOf(entry.supply()),
                                "demand", String.valueOf(entry.demand()), "indicator", Numbers.plain(entry.demandIndicator(), 3))),
                        "time", format.format(new Date(entry.timestamp()))));
            }
        }));
    }

    private void renderSettings(Inventory inventory) {
        DynamicSettings s = dynamic.get();
        inventory.setItem(10, icon(Material.CLOCK, "admin-gui.setting-update", List.of(),
                "interval", s.update().interval() + " " + s.update().unit().name()));
        inventory.setItem(11, icon(Material.SCAFFOLDING, "admin-gui.setting-weights", List.of(),
                "stock", String.valueOf(s.calculation().stockWeight()), "demand", String.valueOf(s.calculation().demandWeight())));
        inventory.setItem(12, icon(Material.REPEATER, "admin-gui.setting-smoothing", List.of(),
                "alpha", String.valueOf(s.calculation().emaAlpha()), "sensitivity", String.valueOf(s.calculation().demandSensitivity())));
        inventory.setItem(13, icon(Material.GOLD_INGOT, "admin-gui.setting-limits", List.of(),
                "min", String.valueOf(s.calculation().minMultiplier()), "max", String.valueOf(s.calculation().maxMultiplier()),
                "change", String.valueOf(s.calculation().maxPriceChange())));
        inventory.setItem(22, icon(s.enabled() ? Material.LIME_CONCRETE : Material.RED_CONCRETE, "admin-gui.toggle-dynamic",
                List.of(), "state", String.valueOf(s.enabled())));
        inventory.setItem(24, icon(Material.CLOCK, "admin-gui.update-now", List.of()));
        inventory.setItem(18, icon(Material.BARRIER, "admin-gui.back", List.of()));
    }

    private List<String> itemLore(ShopItem item) {
        PriceQuote quote = prices.quote(item);
        EconomyKey key = item.economy();
        List<String> lore = new ArrayList<>();
        lore.add(line("admin-gui.line-buy", "price", economy.format(key, quote.buy()), "base", economy.format(key, quote.baseBuy())));
        lore.add(line("admin-gui.line-sell", "price", economy.format(key, quote.sell()), "base", economy.format(key, quote.baseSell())));
        lore.add(line("admin-gui.line-stock", "stock", String.valueOf(quote.stock()), "target", String.valueOf(item.stock().target())));
        lore.add(line("admin-gui.line-multiplier", "multiplier", Numbers.plain(quote.multiplier(), 4), "trend", Numbers.percent(quote.multiplier())));
        lore.add(line("admin-gui.line-currency", "currency", key.display()));
        lore.add(messages.raw("admin-gui.click-manage"));
        return lore;
    }

    private String providers() {
        List<String> names = new ArrayList<>();
        economy.all().forEach(provider -> names.add(provider.id() + (provider.isAvailable() ? "" : "(down)")));
        return names.isEmpty() ? "none" : String.join(", ", names);
    }

    private String line(String key, String... vars) {
        return messages.raw(key, Text.vars(vars));
    }

    private ItemStack icon(Material material, String nameKey, List<String> lore, String... vars) {
        ItemStack stack = new ItemStack(material);
        decorate(stack, messages.raw(nameKey, Text.vars(vars)), Text.apply(lore, Text.vars(vars)));
        return stack;
    }

    private void decorate(ItemStack stack, String name, List<String> lore) {
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return;
        }
        meta.displayName(Text.item(name));
        List<Component> lines = new ArrayList<>();
        if (meta.lore() != null) {
            lines.addAll(meta.lore());
        }
        for (String line : lore) {
            lines.add(Text.item(line));
        }
        meta.lore(lines);
        stack.setItemMeta(meta);
    }
}
