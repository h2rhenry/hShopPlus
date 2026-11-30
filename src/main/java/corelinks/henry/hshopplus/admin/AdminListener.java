package corelinks.henry.hshopplus.admin;

import corelinks.henry.hshopplus.admin.AdminHolder.View;
import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.dynamic.DynamicEconomyEngine;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.storage.BackupService;
import corelinks.henry.hshopplus.util.Text;
import java.util.Optional;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;

public final class AdminListener implements Listener {

    private final Plugin plugin;
    private final AdminGui gui;
    private final AdminOperations operations;
    private final Supplier<ShopCatalog> catalog;
    private final DynamicEconomyEngine engine;
    private final BackupService backups;
    private final Runnable toggleDynamic;
    private final Messages messages;

    public AdminListener(Plugin plugin, AdminGui gui, AdminOperations operations, Supplier<ShopCatalog> catalog,
                         DynamicEconomyEngine engine, BackupService backups, Runnable toggleDynamic, Messages messages) {
        this.plugin = plugin;
        this.gui = gui;
        this.operations = operations;
        this.catalog = catalog;
        this.engine = engine;
        this.backups = backups;
        this.toggleDynamic = toggleDynamic;
        this.messages = messages;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof AdminHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof AdminHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != top) {
            return;
        }
        if (!player.hasPermission("hshopplus.admin")) {
            later(player::closeInventory);
            return;
        }
        int slot = event.getRawSlot();
        switch (holder.view()) {
            case OVERVIEW -> overview(player, slot);
            case MARKET -> market(player, holder, slot);
            case ITEM -> item(player, holder, slot);
            case HISTORY -> {
                if (slot == 49) {
                    later(() -> gui.open(player, View.ITEM, 0, holder.itemId()));
                }
            }
            case SETTINGS -> settings(player, slot);
        }
    }

    private void overview(Player player, int slot) {
        switch (slot) {
            case 10 -> later(() -> gui.open(player, View.MARKET, 0, null));
            case 12 -> later(() -> gui.open(player, View.SETTINGS, 0, null));
            case 14 -> runBackup(player);
            case 16 -> runUpdate(player);
            default -> {
            }
        }
    }

    private void market(Player player, AdminHolder holder, int slot) {
        if (slot == 45) {
            later(() -> gui.open(player, View.MARKET, holder.page() - 1, null));
        } else if (slot == 53) {
            later(() -> gui.open(player, View.MARKET, holder.page() + 1, null));
        } else if (slot == 49) {
            later(() -> gui.open(player, View.OVERVIEW, 0, null));
        } else if (holder.slotItems().containsKey(slot)) {
            String itemId = holder.slotItems().get(slot);
            later(() -> gui.open(player, View.ITEM, 0, itemId));
        }
    }

    private void item(Player player, AdminHolder holder, int slot) {
        Optional<ShopItem> item = catalog.get().item(holder.itemId());
        if (slot == 31 || item.isEmpty()) {
            if (slot == 31) {
                later(() -> gui.open(player, View.MARKET, 0, null));
            }
            return;
        }
        int[] slots = AdminGui.stockSlots();
        int[] steps = AdminGui.stockSteps();
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] == slot) {
                boolean changed = operations.addStock(player.getUniqueId(), player.getName(), item.get(), steps[i]).isPresent();
                if (!changed) {
                    messages.send(player, "command.stock-disabled", Text.vars("item", item.get().id()));
                }
                later(() -> gui.open(player, View.ITEM, 0, holder.itemId()));
                return;
            }
        }
        if (slot == 20) {
            operations.resetItem(player.getUniqueId(), player.getName(), item.get());
            later(() -> gui.open(player, View.ITEM, 0, holder.itemId()));
        } else if (slot == 22) {
            later(() -> gui.open(player, View.HISTORY, 0, holder.itemId()));
        }
    }

    private void settings(Player player, int slot) {
        switch (slot) {
            case 22 -> {
                toggleDynamic.run();
                later(() -> gui.open(player, View.SETTINGS, 0, null));
            }
            case 24 -> runUpdate(player);
            case 18 -> later(() -> gui.open(player, View.OVERVIEW, 0, null));
            default -> {
            }
        }
    }

    private void runUpdate(Player player) {
        engine.runManual().thenAccept(summary -> later(() -> messages.send(player, "command.economy-updated",
                Text.vars("processed", String.valueOf(summary.processed()), "changed", String.valueOf(summary.changed())))));
    }

    private void runBackup(Player player) {
        backups.backupNow().thenAccept(path -> later(() -> messages.send(player, "command.backup-done",
                Text.vars("file", path.getFileName().toString()))));
    }

    private void later(Runnable task) {
        Bukkit.getScheduler().runTask(plugin, task);
    }
}
