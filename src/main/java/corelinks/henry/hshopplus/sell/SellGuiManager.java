package corelinks.henry.hshopplus.sell;

import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.config.PluginSettings;
import corelinks.henry.hshopplus.config.PluginSettings.SellButton;
import corelinks.henry.hshopplus.config.PluginSettings.SellSettings;
import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.item.ItemSpec;
import corelinks.henry.hshopplus.menu.IconRenderer;
import corelinks.henry.hshopplus.sell.SellMenuHolder.Pending;
import corelinks.henry.hshopplus.sell.SellMenuHolder.Scope;
import corelinks.henry.hshopplus.transaction.TradeResult;
import corelinks.henry.hshopplus.transaction.TradeResult.Outcome;
import corelinks.henry.hshopplus.util.Inventories;
import corelinks.henry.hshopplus.util.SoundPlayer;
import corelinks.henry.hshopplus.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public final class SellGuiManager {

    private final Plugin plugin;
    private final Supplier<PluginSettings> settings;
    private final SellService sells;
    private final EconomyRegistry economy;
    private final Messages messages;
    private final SoundPlayer sounds;
    private final IconRenderer icons;
    private final Map<UUID, SellMenuHolder> sessions = new ConcurrentHashMap<>();

    public SellGuiManager(Plugin plugin, Supplier<PluginSettings> settings, SellService sells, EconomyRegistry economy,
                          Messages messages, SoundPlayer sounds, IconRenderer icons) {
        this.plugin = plugin;
        this.settings = settings;
        this.sells = sells;
        this.economy = economy;
        this.messages = messages;
        this.sounds = sounds;
        this.icons = icons;
    }

    public void open(Player player) {
        if (!player.hasPermission("hshopplus.sell")) {
            messages.send(player, "trade.no-permission");
            return;
        }
        SellSettings sell = settings.get().sell();
        Optional<String> problem = economy.problem(sell.economy());
        if (problem.isPresent()) {
            messages.send(player, "trade.provider-unavailable", Text.vars("provider", sell.economy().display()));
            return;
        }
        SellMenuHolder holder = new SellMenuHolder(player.getUniqueId());
        Inventory inventory = Bukkit.createInventory(holder, sell.size(), Text.colorize(sell.title()));
        holder.attach(inventory);
        sessions.put(player.getUniqueId(), holder);
        renderControls(player, holder);
        player.openInventory(inventory);
        sounds.play(player, "menu-open");
    }

    public void refresh(Player player, SellMenuHolder holder) {
        if (sessions.get(player.getUniqueId()) == holder && player.getOpenInventory().getTopInventory() == holder.getInventory()) {
            renderControls(player, holder);
        }
    }

    public void scheduleRefresh(Player player, SellMenuHolder holder) {
        Bukkit.getScheduler().runTask(plugin, () -> refresh(player, holder));
    }

    public void handleControl(Player player, SellMenuHolder holder, int slot) {
        SellSettings sell = settings.get().sell();
        if (slot == sell.cancel().slot()) {
            sounds.play(player, "menu-click");
            Bukkit.getScheduler().runTask(plugin, () -> player.closeInventory());
        } else if (slot == sell.confirm().slot()) {
            confirmGui(player, holder, sell);
        } else if (slot == sell.sellAll().slot()) {
            confirmInventory(player, holder, sell);
        }
    }

    public void handleIndividual(Player player, SellMenuHolder holder, int slot) {
        SellSettings sell = settings.get().sell();
        EconomyKey key = sell.economy();
        SellSource source = new InventorySellSource(holder.getInventory(), index -> index == slot, stack -> true, Integer.MAX_VALUE);
        SellPreview preview = sells.preview(source, key);
        if (preview.lines().isEmpty()) {
            messages.send(player, "sell.unsellable-item");
            sounds.play(player, "failure");
            return;
        }
        Predicate<SellPreview> expectation;
        if (sell.confirmIndividual()) {
            Pending pending = holder.pending();
            if (pending == null || pending.scope() != Scope.SLOT || pending.slot() != slot) {
                prompt(player, holder, new Pending(Scope.SLOT, slot, preview.snapshot()), preview);
                return;
            }
            SellSnapshot expected = pending.snapshot();
            expectation = candidate -> candidate.snapshot().equals(expected);
        } else {
            Map<String, Double> shown = holder.displayed().unitPrices();
            expectation = candidate -> candidate.snapshot().unitPrices().entrySet().stream()
                    .allMatch(entry -> entry.getValue().equals(shown.get(entry.getKey())));
        }
        executeAndReport(player, holder, source, key, expectation, new Pending(Scope.SLOT, slot, preview.snapshot()));
    }

    public void returnItems(Player player, SellMenuHolder holder) {
        if (!holder.markReturned()) {
            return;
        }
        sessions.remove(holder.viewerId(), holder);
        Inventory inventory = holder.getInventory();
        for (int slot = 0; slot < settings.get().sell().itemAreaSize() && slot < inventory.getSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!Inventories.isEmpty(stack)) {
                inventory.setItem(slot, null);
                Inventories.giveOrDrop(player, stack);
            }
        }
    }

    public void returnForPlayer(Player player) {
        SellMenuHolder holder = sessions.get(player.getUniqueId());
        if (holder != null) {
            returnItems(player, holder);
        }
    }

    public void closeAll() {
        for (SellMenuHolder holder : List.copyOf(sessions.values())) {
            Player player = Bukkit.getPlayer(holder.viewerId());
            if (player != null) {
                returnItems(player, holder);
                player.closeInventory();
            }
        }
    }

    private void confirmGui(Player player, SellMenuHolder holder, SellSettings sell) {
        EconomyKey key = sell.economy();
        SellSource source = guiSource(holder, sell);
        SellPreview preview = sells.preview(source, key);
        if (preview.lines().isEmpty()) {
            messages.send(player, "sell.nothing");
            sounds.play(player, "failure");
            return;
        }
        SellSnapshot expected = holder.displayed();
        if (sell.confirmGui()) {
            Pending pending = holder.pending();
            if (pending == null || pending.scope() != Scope.GUI) {
                prompt(player, holder, new Pending(Scope.GUI, -1, preview.snapshot()), preview);
                return;
            }
            expected = pending.snapshot();
        }
        SellSnapshot finalExpected = expected;
        executeAndReport(player, holder, source, key, candidate -> candidate.snapshot().equals(finalExpected),
                new Pending(Scope.GUI, -1, preview.snapshot()));
    }

    private void confirmInventory(Player player, SellMenuHolder holder, SellSettings sell) {
        EconomyKey key = sell.economy();
        SellSource source = sells.wholePlayerSource(player.getInventory());
        SellPreview preview = sells.preview(source, key);
        if (preview.lines().isEmpty()) {
            messages.send(player, "sell.nothing-inventory");
            sounds.play(player, "failure");
            return;
        }
        Pending pending = holder.pending();
        if (pending == null || pending.scope() != Scope.INVENTORY) {
            prompt(player, holder, new Pending(Scope.INVENTORY, -1, preview.snapshot()), preview);
            return;
        }
        SellSnapshot expected = pending.snapshot();
        executeAndReport(player, holder, source, key, candidate -> candidate.snapshot().equals(expected),
                new Pending(Scope.INVENTORY, -1, preview.snapshot()));
    }

    private void prompt(Player player, SellMenuHolder holder, Pending pending, SellPreview preview) {
        holder.setPending(pending);
        messages.send(player, "sell.confirm-prompt", Text.vars("price", economy.format(preview.key(), preview.total()),
                "amount", String.valueOf(preview.sellableItems())));
        sounds.play(player, "confirm-prompt");
        renderControls(player, holder);
    }

    private void executeAndReport(Player player, SellMenuHolder holder, SellSource source, EconomyKey key,
                                  Predicate<SellPreview> expectation, Pending retry) {
        SellSettings sell = settings.get().sell();
        TradeResult result = sells.execute(player, source, key, expectation);
        holder.setPending(null);
        if (result.outcome() == Outcome.PRICE_CHANGED) {
            SellPreview fresh = sells.preview(source, key);
            boolean needsConfirmation = switch (retry.scope()) {
                case GUI -> sell.confirmGui();
                case SLOT -> sell.confirmIndividual();
                case INVENTORY -> true;
            };
            if (needsConfirmation && !fresh.lines().isEmpty()) {
                holder.setPending(new Pending(retry.scope(), retry.slot(), fresh.snapshot()));
            }
        }
        messages.send(player, result.messageKey(), result.vars());
        sounds.play(player, result.isSuccess() ? "sell-success" : "failure");
        if (result.isSuccess()) {
            returnUnsold(player, holder, sell);
            if (!sell.keepOpen()) {
                Bukkit.getScheduler().runTask(plugin, () -> player.closeInventory());
                return;
            }
        }
        renderControls(player, holder);
    }

    private void returnUnsold(Player player, SellMenuHolder holder, SellSettings sell) {
        Inventory inventory = holder.getInventory();
        SellPreview remaining = sells.preview(guiSource(holder, sell), sell.economy());
        if (remaining.unsellableItems() == 0) {
            return;
        }
        for (int slot = 0; slot < sell.itemAreaSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!Inventories.isEmpty(stack) && sells.identify(stack, sell.economy()).isEmpty()) {
                inventory.setItem(slot, null);
                Inventories.giveOrDrop(player, stack);
            }
        }
        messages.send(player, "sell.returned-unsellable");
    }

    private SellSource guiSource(SellMenuHolder holder, SellSettings sell) {
        return new InventorySellSource(holder.getInventory(), slot -> slot < sell.itemAreaSize(), stack -> true, Integer.MAX_VALUE);
    }

    private void renderControls(Player player, SellMenuHolder holder) {
        SellSettings sell = settings.get().sell();
        Inventory inventory = holder.getInventory();
        SellPreview preview = sells.preview(guiSource(holder, sell), sell.economy());
        holder.setDisplayed(preview.snapshot());
        ItemStack filler = icons.render(sell.filler(), player, Map.of());
        for (int slot = sell.itemAreaSize(); slot < sell.size(); slot++) {
            inventory.setItem(slot, filler.clone());
        }
        Map<String, String> vars = Text.vars("total", economy.format(sell.economy(), preview.total()),
                "count", String.valueOf(preview.sellableItems()), "unsellable", String.valueOf(preview.unsellableItems()));
        Pending pending = holder.pending();
        inventory.setItem(sell.confirm().slot(), button(sell.confirm(), pending != null && pending.scope() == Scope.GUI, player, vars));
        inventory.setItem(sell.cancel().slot(), button(sell.cancel(), false, player, vars));
        inventory.setItem(sell.sellAll().slot(), button(sell.sellAll(), pending != null && pending.scope() == Scope.INVENTORY,
                player, pending != null && pending.scope() == Scope.INVENTORY
                        ? Text.vars("total", economy.format(sell.economy(), pending.snapshot().total()), "count", "", "unsellable", "")
                        : vars));
        inventory.setItem(sell.info().slot(), infoIcon(sell, preview, player, vars));
    }

    private ItemStack button(SellButton button, boolean pending, Player player, Map<String, String> vars) {
        ItemSpec spec = pending && button.pendingIcon() != null ? button.pendingIcon() : button.icon();
        return icons.render(spec, player, vars);
    }

    private ItemStack infoIcon(SellSettings sell, SellPreview preview, Player player, Map<String, String> vars) {
        PluginSettings.SellInfo info = sell.info();
        List<String> lore = new ArrayList<>(info.icon().lore());
        if (preview.lines().isEmpty()) {
            lore.addAll(info.emptyLore());
        } else {
            int shown = 0;
            for (SellLine line : preview.lines()) {
                if (shown >= info.maxLines()) {
                    break;
                }
                lore.add(Text.apply(info.lineFormat(), Text.vars("amount", String.valueOf(line.amount()),
                        "item", line.item().displayName(), "unit", economy.format(sell.economy(), line.unitPrice()),
                        "total", economy.format(sell.economy(), line.total()))));
                shown++;
            }
            if (preview.lines().size() > shown) {
                lore.add(Text.apply("&8... +{more}", Text.vars("more", String.valueOf(preview.lines().size() - shown))));
            }
            lore.addAll(info.footerLore());
        }
        return icons.render(info.icon().withText(info.icon().name(), lore), player, vars);
    }
}
