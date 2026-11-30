package corelinks.henry.hshopplus.command;

import corelinks.henry.hshopplus.admin.AdminGui;
import corelinks.henry.hshopplus.admin.AdminHolder.View;
import corelinks.henry.hshopplus.admin.AdminOperations;
import corelinks.henry.hshopplus.config.DynamicSettings;
import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.dynamic.DynamicEconomyEngine;
import corelinks.henry.hshopplus.dynamic.MarketHistoryService;
import corelinks.henry.hshopplus.dynamic.MarketState;
import corelinks.henry.hshopplus.dynamic.PriceManager;
import corelinks.henry.hshopplus.dynamic.PriceQuote;
import corelinks.henry.hshopplus.dynamic.StockService;
import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.economy.EconomyProvider;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.transaction.TransactionRecord;
import corelinks.henry.hshopplus.util.Numbers;
import corelinks.henry.hshopplus.util.Text;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

public final class AdminCommand implements CommandExecutor, TabCompleter {

    private static final List<String> ROOT = List.of("reload", "price", "stock", "economy", "admin", "help");
    private static final List<String> ECONOMY = List.of("status", "update", "history", "set", "reset");
    private static final List<String> STOCK = List.of("set", "add", "remove");

    private final Plugin plugin;
    private final Reloader reloader;
    private final Supplier<ShopCatalog> catalog;
    private final PriceManager prices;
    private final StockService stock;
    private final AdminOperations operations;
    private final DynamicEconomyEngine engine;
    private final MarketHistoryService history;
    private final EconomyRegistry economy;
    private final Supplier<DynamicSettings> dynamic;
    private final AdminGui gui;
    private final Messages messages;

    public AdminCommand(Plugin plugin, Reloader reloader, Supplier<ShopCatalog> catalog, PriceManager prices,
                        StockService stock, AdminOperations operations, DynamicEconomyEngine engine,
                        MarketHistoryService history, EconomyRegistry economy, Supplier<DynamicSettings> dynamic,
                        AdminGui gui, Messages messages) {
        this.plugin = plugin;
        this.reloader = reloader;
        this.catalog = catalog;
        this.prices = prices;
        this.stock = stock;
        this.operations = operations;
        this.engine = engine;
        this.history = history;
        this.economy = economy;
        this.dynamic = dynamic;
        this.gui = gui;
        this.messages = messages;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String @NotNull [] args) {
        if (!sender.hasPermission("hshopplus.admin")) {
            messages.send(sender, "command.no-permission");
            return true;
        }
        if (args.length == 0) {
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> reload(sender, args);
            case "price" -> price(sender, args);
            case "stock" -> stock(sender, args);
            case "economy" -> economy(sender, args);
            case "admin" -> openAdmin(sender);
            default -> help(sender);
        }
        return true;
    }

    private void help(CommandSender sender) {
        for (String line : messages.lines("command.help")) {
            sender.sendMessage(Text.colorize(line));
        }
    }

    private void reload(CommandSender sender, String[] args) {
        String shop = args.length > 1 ? args[1] : null;
        int issues = reloader.reload(shop);
        if (issues < 0) {
            messages.send(sender, "command.reload-shop-missing", Text.vars("shop", shop));
        } else if (shop == null) {
            messages.send(sender, "command.reload-done", Text.vars("issues", String.valueOf(issues)));
        } else {
            messages.send(sender, "command.reload-shop-done", Text.vars("shop", shop, "issues", String.valueOf(issues)));
        }
    }

    private Optional<ShopItem> item(CommandSender sender, String key) {
        Optional<ShopItem> item = catalog.get().find(key);
        if (item.isEmpty()) {
            messages.send(sender, "command.unknown-item", Text.vars("item", key));
        }
        return item;
    }

    private void price(CommandSender sender, String[] args) {
        if (args.length < 2) {
            help(sender);
            return;
        }
        item(sender, args[1]).ifPresent(item -> {
            PriceQuote quote = prices.quote(item);
            EconomyKey key = item.economy();
            messages.send(sender, "command.price", Text.vars("item", item.id(), "buy", economy.format(key, quote.buy()),
                    "sell", economy.format(key, quote.sell()), "base_buy", economy.format(key, quote.baseBuy()),
                    "base_sell", economy.format(key, quote.baseSell()), "multiplier", Numbers.plain(quote.multiplier(), 4),
                    "currency", key.display()));
        });
    }

    private void stock(CommandSender sender, String[] args) {
        if (args.length == 2) {
            item(sender, args[1]).ifPresent(item -> {
                if (!stock.tracked(item)) {
                    messages.send(sender, "command.stock-disabled", Text.vars("item", item.id()));
                    return;
                }
                messages.send(sender, "command.stock", Text.vars("item", item.id(), "stock", String.valueOf(stock.stock(item)),
                        "target", String.valueOf(item.stock().target())));
            });
            return;
        }
        if (args.length != 4 || !STOCK.contains(args[1].toLowerCase(Locale.ROOT))) {
            help(sender);
            return;
        }
        Optional<ShopItem> item = item(sender, args[2]);
        if (item.isEmpty()) {
            return;
        }
        long amount;
        try {
            amount = Long.parseLong(args[3]);
        } catch (NumberFormatException exception) {
            messages.send(sender, "command.invalid-number", Text.vars("value", args[3]));
            return;
        }
        if (amount < 0) {
            messages.send(sender, "command.invalid-number", Text.vars("value", args[3]));
            return;
        }
        UUID actor = sender instanceof Player player ? player.getUniqueId() : TransactionRecord.CONSOLE;
        Optional<MarketState> result = switch (args[1].toLowerCase(Locale.ROOT)) {
            case "set" -> operations.setStock(actor, sender.getName(), item.get(), amount);
            case "add" -> operations.addStock(actor, sender.getName(), item.get(), amount);
            default -> operations.addStock(actor, sender.getName(), item.get(), -amount);
        };
        if (result.isEmpty()) {
            messages.send(sender, "command.stock-disabled", Text.vars("item", item.get().id()));
        } else {
            messages.send(sender, "command.stock-changed", Text.vars("item", item.get().id(),
                    "stock", String.valueOf(result.get().stock())));
        }
    }

    private void economy(CommandSender sender, String[] args) {
        if (args.length < 2) {
            help(sender);
            return;
        }
        UUID actor = sender instanceof Player player ? player.getUniqueId() : TransactionRecord.CONSOLE;
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "status" -> status(sender);
            case "update" -> engine.runManual().thenAccept(summary -> later(() -> messages.send(sender, "command.economy-updated",
                    Text.vars("processed", String.valueOf(summary.processed()), "changed", String.valueOf(summary.changed())))));
            case "history" -> {
                if (args.length < 3) {
                    help(sender);
                } else {
                    item(sender, args[2]).ifPresent(item -> showHistory(sender, item));
                }
            }
            case "set" -> {
                if (args.length < 4) {
                    help(sender);
                    return;
                }
                Optional<ShopItem> item = item(sender, args[2]);
                if (item.isEmpty()) {
                    return;
                }
                double price;
                try {
                    price = Double.parseDouble(args[3]);
                } catch (NumberFormatException exception) {
                    messages.send(sender, "command.invalid-number", Text.vars("value", args[3]));
                    return;
                }
                if (operations.setPrice(actor, sender.getName(), item.get(), price).isEmpty()) {
                    messages.send(sender, "command.price-invalid", Text.vars("item", item.get().id()));
                } else {
                    messages.send(sender, "command.price-set", Text.vars("item", item.get().id(),
                            "price", economy.format(item.get().economy(), price)));
                }
            }
            case "reset" -> {
                if (args.length < 3) {
                    help(sender);
                    return;
                }
                item(sender, args[2]).ifPresent(item -> {
                    operations.resetItem(actor, sender.getName(), item);
                    messages.send(sender, "command.reset-done", Text.vars("item", item.id()));
                });
            }
            default -> help(sender);
        }
    }

    private void status(CommandSender sender) {
        DynamicSettings settings = dynamic.get();
        List<String> providers = new ArrayList<>();
        for (EconomyProvider provider : economy.all()) {
            providers.add(provider.id() + "=" + (provider.isAvailable() ? "up" : "down"));
        }
        long remaining = engine.nextUpdateAt() - System.currentTimeMillis();
        for (String line : messages.lines("command.status")) {
            sender.sendMessage(Text.colorize(Text.apply(line, Text.vars(
                    "enabled", String.valueOf(settings.enabled()),
                    "interval", settings.update().interval() + " " + settings.update().unit().name(),
                    "next", settings.enabled() ? Numbers.duration(remaining) : "disabled",
                    "items", String.valueOf(catalog.get().items().size()),
                    "providers", providers.isEmpty() ? "none" : String.join(", ", providers)))));
        }
    }

    private void showHistory(CommandSender sender, ShopItem item) {
        EconomyKey key = item.economy();
        history.priceHistory(item.id(), 10).thenAccept(entries -> later(() -> {
            if (entries.isEmpty()) {
                messages.send(sender, "command.history-empty", Text.vars("item", item.id()));
                return;
            }
            messages.send(sender, "command.history-header", Text.vars("item", item.id()));
            SimpleDateFormat format = new SimpleDateFormat("MM-dd HH:mm");
            entries.forEach(entry -> messages.sendPlain(sender, "command.history-line", Text.vars(
                    "time", format.format(new Date(entry.timestamp())),
                    "old_buy", economy.format(key, entry.previousBuy()), "new_buy", economy.format(key, entry.newBuy()),
                    "old_sell", economy.format(key, entry.previousSell()), "new_sell", economy.format(key, entry.newSell()),
                    "multiplier", Numbers.plain(entry.multiplier(), 3), "stock", String.valueOf(entry.stock()))));
        }));
    }

    private void openAdmin(CommandSender sender) {
        if (sender instanceof Player player) {
            gui.open(player, View.OVERVIEW, 0, null);
        } else {
            messages.send(sender, "command.player-only");
        }
    }

    private void later(Runnable task) {
        Bukkit.getScheduler().runTask(plugin, task);
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, String @NotNull [] args) {
        if (!sender.hasPermission("hshopplus.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(ROOT, args[0]);
        }
        String root = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (root) {
                case "reload" -> filter(catalog.get().menus().stream().map(menu -> menu.id()).toList(), args[1]);
                case "price", "stock" -> {
                    List<String> options = new ArrayList<>(itemIds());
                    if (root.equals("stock")) {
                        options.addAll(STOCK);
                    }
                    yield filter(options, args[1]);
                }
                case "economy" -> filter(ECONOMY, args[1]);
                default -> List.of();
            };
        }
        if (args.length == 3) {
            if (root.equals("economy") && List.of("history", "set", "reset").contains(args[1].toLowerCase(Locale.ROOT))) {
                return filter(itemIds(), args[2]);
            }
            if (root.equals("stock") && STOCK.contains(args[1].toLowerCase(Locale.ROOT))) {
                return filter(itemIds(), args[2]);
            }
        }
        if (args.length == 4 && root.equals("stock") && STOCK.contains(args[1].toLowerCase(Locale.ROOT))) {
            return filter(List.of("1", "10", "100", "1000"), args[3]);
        }
        return List.of();
    }

    private List<String> itemIds() {
        return catalog.get().items().stream().map(ShopItem::id).toList();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
