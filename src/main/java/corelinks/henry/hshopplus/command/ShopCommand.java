package corelinks.henry.hshopplus.command;

import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.config.PluginSettings;
import corelinks.henry.hshopplus.menu.MenuManager;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopMenuDefinition;
import corelinks.henry.hshopplus.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class ShopCommand implements CommandExecutor, TabCompleter {

    private final MenuManager menus;
    private final Supplier<ShopCatalog> catalog;
    private final Supplier<PluginSettings> settings;
    private final Messages messages;

    public ShopCommand(MenuManager menus, Supplier<ShopCatalog> catalog, Supplier<PluginSettings> settings, Messages messages) {
        this.menus = menus;
        this.catalog = catalog;
        this.settings = settings;
        this.messages = messages;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String @NotNull [] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "command.player-only");
            return true;
        }
        if (!player.hasPermission("hshopplus.use")) {
            messages.send(player, "command.no-permission");
            return true;
        }
        String menuId = args.length > 0 ? args[0] : settings.get().shop().mainMenu();
        if (!menus.open(player, menuId)) {
            messages.send(player, "menu.not-found", Text.vars("menu", menuId));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, String @NotNull [] args) {
        List<String> result = new ArrayList<>();
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (ShopMenuDefinition menu : catalog.get().menus()) {
                if (menu.id().startsWith(prefix) && (menu.permission() == null || sender.hasPermission(menu.permission()))) {
                    result.add(menu.id());
                }
            }
        }
        return result;
    }
}
