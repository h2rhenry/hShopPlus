package corelinks.henry.hshopplus.sell;

import corelinks.henry.hshopplus.config.PluginSettings;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;

public final class SellListener implements Listener {

    private final SellGuiManager manager;
    private final Supplier<PluginSettings> settings;

    public SellListener(SellGuiManager manager, Supplier<PluginSettings> settings) {
        this.manager = manager;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof SellMenuHolder holder) || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int itemArea = settings.get().sell().itemAreaSize();
        int raw = event.getRawSlot();
        boolean inTop = raw >= 0 && raw < top.getSize();
        if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        if (inTop && raw >= itemArea) {
            event.setCancelled(true);
            if (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT) {
                manager.handleControl(player, holder, raw);
            }
            return;
        }
        if (inTop && (event.getClick() == ClickType.DROP || event.getClick() == ClickType.CONTROL_DROP)) {
            event.setCancelled(true);
            manager.handleIndividual(player, holder, raw);
            return;
        }
        holder.setPending(null);
        manager.scheduleRefresh(player, holder);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof SellMenuHolder holder) || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int itemArea = settings.get().sell().itemAreaSize();
        for (int raw : event.getRawSlots()) {
            if (raw >= itemArea && raw < top.getSize()) {
                event.setCancelled(true);
                return;
            }
        }
        holder.setPending(null);
        manager.scheduleRefresh(player, holder);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder(false) instanceof SellMenuHolder holder && event.getPlayer() instanceof Player player) {
            manager.returnItems(player, holder);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.returnForPlayer(event.getPlayer());
    }
}
