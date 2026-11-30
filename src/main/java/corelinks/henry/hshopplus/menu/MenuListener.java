package corelinks.henry.hshopplus.menu;

import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.config.PluginSettings;
import corelinks.henry.hshopplus.shop.ButtonDefinition;
import corelinks.henry.hshopplus.shop.MenuAction;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.util.SoundPlayer;
import corelinks.henry.hshopplus.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;

public final class MenuListener implements Listener {

    private final MenuManager menus;
    private final MenuTradeHandler trades;
    private final MenuActionExecutor executor;
    private final Supplier<PluginSettings> settings;
    private final Messages messages;
    private final SoundPlayer sounds;
    private final Map<UUID, Long> lastClick = new ConcurrentHashMap<>();

    public MenuListener(MenuManager menus, MenuTradeHandler trades, MenuActionExecutor executor,
                        Supplier<PluginSettings> settings, Messages messages, SoundPlayer sounds) {
        this.menus = menus;
        this.trades = trades;
        this.executor = executor;
        this.settings = settings;
        this.messages = messages;
        this.sounds = sounds;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof MenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != top) {
            return;
        }
        MenuHolder.Binding binding = holder.bindings().get(event.getRawSlot());
        if (binding == null || cooldown(player.getUniqueId())) {
            return;
        }
        if (binding.item() != null) {
            handleItem(player, holder, binding, event.getClick());
        } else {
            handleButton(player, holder, binding.button(), event.getClick());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastClick.remove(event.getPlayer().getUniqueId());
    }

    private boolean cooldown(UUID playerId) {
        long now = System.currentTimeMillis();
        Long previous = lastClick.put(playerId, now);
        return previous != null && now - previous < settings.get().shop().clickCooldownMillis();
    }

    private void handleItem(Player player, MenuHolder holder, MenuHolder.Binding binding, ClickType click) {
        ShopItem item = binding.item();
        int max = settings.get().shop().maxQuantity();
        switch (click) {
            case LEFT -> trades.buy(player, holder, item, holder.quantity(), binding.shownBuy());
            case SHIFT_LEFT -> trades.buy(player, holder, item, Math.min(64, max), binding.shownBuy());
            case RIGHT -> trades.sell(player, holder, item, holder.quantity(), binding.shownSell());
            case SHIFT_RIGHT -> trades.sell(player, holder, item, Integer.MAX_VALUE, binding.shownSell());
            default -> {
            }
        }
    }

    private void handleButton(Player player, MenuHolder holder, ButtonDefinition button, ClickType click) {
        if (button.permission() != null && !player.hasPermission(button.permission())) {
            String deny = button.denyMessage();
            if (deny == null || deny.isEmpty()) {
                messages.send(player, "menu.no-permission");
            } else {
                player.sendMessage(Text.colorize(deny));
            }
            sounds.play(player, "failure");
            return;
        }
        sounds.play(player, "menu-click");
        if (button.role() == ButtonDefinition.Role.PREVIOUS || button.role() == ButtonDefinition.Role.NEXT) {
            holder.setPage(holder.page() + (button.role() == ButtonDefinition.Role.NEXT ? 1 : -1));
            menus.render(holder, player);
        }
        List<MenuAction> actions = new ArrayList<>();
        if (click.isLeftClick()) {
            actions.addAll(button.leftActions());
        } else if (click.isRightClick()) {
            actions.addAll(button.rightActions());
        }
        actions.addAll(button.actions());
        executor.run(player, holder, actions);
    }
}
