package corelinks.henry.hshopplus.menu;

import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.config.PluginSettings;
import corelinks.henry.hshopplus.integration.PlaceholderApplier;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopMenuDefinition;
import corelinks.henry.hshopplus.util.SoundPlayer;
import corelinks.henry.hshopplus.util.Text;
import java.util.Optional;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class MenuManager {

    private final Supplier<ShopCatalog> catalog;
    private final Supplier<PluginSettings> settings;
    private final MenuRenderer renderer;
    private final Messages messages;
    private final SoundPlayer sounds;
    private final Supplier<PlaceholderApplier> placeholders;

    public MenuManager(Supplier<ShopCatalog> catalog, Supplier<PluginSettings> settings, MenuRenderer renderer,
                       Messages messages, SoundPlayer sounds, Supplier<PlaceholderApplier> placeholders) {
        this.catalog = catalog;
        this.settings = settings;
        this.renderer = renderer;
        this.messages = messages;
        this.sounds = sounds;
        this.placeholders = placeholders;
    }

    public boolean open(Player player, String menuId) {
        Optional<ShopMenuDefinition> found = catalog.get().menu(menuId);
        if (found.isEmpty()) {
            return false;
        }
        ShopMenuDefinition definition = found.get();
        if (definition.permission() != null && !player.hasPermission(definition.permission())) {
            messages.send(player, "menu.no-permission");
            sounds.play(player, "failure");
            return true;
        }
        MenuHolder holder = new MenuHolder(definition, settings.get().shop().defaultQuantity());
        Inventory inventory = Bukkit.createInventory(holder, definition.size(),
                Text.colorize(placeholders.get().apply(player, definition.title())));
        holder.attach(inventory);
        renderer.render(holder, player);
        player.openInventory(inventory);
        sounds.play(player, "menu-open");
        return true;
    }

    public void render(MenuHolder holder, Player player) {
        renderer.render(holder, player);
    }
}
