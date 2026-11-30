package corelinks.henry.hshopplus.menu;

import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.config.PluginSettings;
import corelinks.henry.hshopplus.integration.PlaceholderApplier;
import corelinks.henry.hshopplus.sell.SellGuiManager;
import corelinks.henry.hshopplus.shop.MenuAction;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.util.SoundPlayer;
import corelinks.henry.hshopplus.util.Text;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class MenuActionExecutor {

    private final Plugin plugin;
    private final MenuManager menus;
    private final MenuTradeHandler trades;
    private final SellGuiManager sellGui;
    private final Supplier<ShopCatalog> catalog;
    private final Supplier<PluginSettings> settings;
    private final Messages messages;
    private final SoundPlayer sounds;
    private final Supplier<PlaceholderApplier> placeholders;

    public MenuActionExecutor(Plugin plugin, MenuManager menus, MenuTradeHandler trades, SellGuiManager sellGui,
                              Supplier<ShopCatalog> catalog, Supplier<PluginSettings> settings, Messages messages,
                              SoundPlayer sounds, Supplier<PlaceholderApplier> placeholders) {
        this.plugin = plugin;
        this.menus = menus;
        this.trades = trades;
        this.sellGui = sellGui;
        this.catalog = catalog;
        this.settings = settings;
        this.messages = messages;
        this.sounds = sounds;
        this.placeholders = placeholders;
    }

    public void run(Player player, MenuHolder holder, List<MenuAction> actions) {
        for (MenuAction action : actions) {
            execute(player, holder, action);
        }
    }

    private void execute(Player player, MenuHolder holder, MenuAction action) {
        String argument = action.argument();
        switch (action.type()) {
            case OPEN -> later(() -> {
                if (!menus.open(player, argument)) {
                    messages.send(player, "menu.not-found", Text.vars("menu", argument));
                }
            });
            case BACK -> {
                String parent = holder.definition().parent();
                if (parent == null) {
                    later(player::closeInventory);
                } else {
                    later(() -> menus.open(player, parent));
                }
            }
            case CLOSE -> later(player::closeInventory);
            case SOUND -> sounds.playRaw(player, argument);
            case MESSAGE -> player.sendMessage(Text.colorize(placeholders.get().apply(player, argument)));
            case PLAYER_COMMAND -> later(() -> player.performCommand(argument.startsWith("/") ? argument.substring(1) : argument));
            case BUY -> tradeAction(player, holder, argument, true);
            case SELL -> tradeAction(player, holder, argument, false);
            case QUANTITY -> {
                changeQuantity(holder, argument);
                menus.render(holder, player);
            }
            case SELL_GUI -> later(() -> sellGui.open(player));
            case REFRESH -> menus.render(holder, player);
        }
    }

    private void tradeAction(Player player, MenuHolder holder, String argument, boolean buy) {
        String[] parts = argument.split("\\s+");
        Optional<ShopItem> item = catalog.get().item(parts[0]);
        if (item.isEmpty()) {
            messages.send(player, "menu.unknown-item", Text.vars("item", parts[0]));
            return;
        }
        int quantity = holder.quantity();
        if (parts.length > 1) {
            quantity = parseInt(parts[1], quantity);
        }
        if (buy) {
            trades.buy(player, holder, item.get(), quantity, Double.NaN);
        } else {
            trades.sell(player, holder, item.get(), quantity, Double.NaN);
        }
    }

    private void changeQuantity(MenuHolder holder, String argument) {
        int max = settings.get().shop().maxQuantity();
        int current = holder.quantity();
        int updated;
        if (argument.startsWith("+") || argument.startsWith("-")) {
            updated = current + parseInt(argument.substring(argument.startsWith("+") ? 1 : 0), 0);
        } else {
            updated = parseInt(argument, current);
        }
        holder.setQuantity(Math.max(1, Math.min(max, updated)));
    }

    private static int parseInt(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private void later(Runnable task) {
        Bukkit.getScheduler().runTask(plugin, task);
    }
}
