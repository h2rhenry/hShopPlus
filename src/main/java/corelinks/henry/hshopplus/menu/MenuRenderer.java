package corelinks.henry.hshopplus.menu;

import corelinks.henry.hshopplus.config.PluginSettings;
import corelinks.henry.hshopplus.dynamic.PriceManager;
import corelinks.henry.hshopplus.dynamic.PriceQuote;
import corelinks.henry.hshopplus.dynamic.StockService;
import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.integration.PlaceholderApplier;
import corelinks.henry.hshopplus.item.ItemService;
import corelinks.henry.hshopplus.shop.ButtonDefinition;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.shop.ShopMenuDefinition;
import corelinks.henry.hshopplus.util.Numbers;
import corelinks.henry.hshopplus.util.Text;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class MenuRenderer {

    private final IconRenderer icons;
    private final ItemService items;
    private final PriceManager prices;
    private final StockService stock;
    private final EconomyRegistry economy;
    private final Supplier<PluginSettings> settings;
    private final Supplier<ShopCatalog> catalog;
    private final Supplier<PlaceholderApplier> placeholders;

    public MenuRenderer(IconRenderer icons, ItemService items, PriceManager prices, StockService stock,
                        EconomyRegistry economy, Supplier<PluginSettings> settings, Supplier<ShopCatalog> catalog,
                        Supplier<PlaceholderApplier> placeholders) {
        this.icons = icons;
        this.items = items;
        this.prices = prices;
        this.stock = stock;
        this.economy = economy;
        this.settings = settings;
        this.catalog = catalog;
        this.placeholders = placeholders;
    }

    public void render(MenuHolder holder, Player player) {
        Inventory inventory = holder.getInventory();
        ShopMenuDefinition definition = holder.definition();
        inventory.clear();
        holder.bindings().clear();
        holder.setPage(holder.page());
        Map<String, String> pageVars = Text.vars("page", String.valueOf(holder.page() + 1),
                "pages", String.valueOf(definition.pageCount()), "quantity", String.valueOf(holder.quantity()));
        if (definition.fill() != null) {
            ItemStack fill = icons.render(definition.fill(), player, pageVars);
            for (int slot = 0; slot < inventory.getSize(); slot++) {
                inventory.setItem(slot, fill.clone());
            }
        }
        renderContent(holder, player, inventory, definition);
        for (ButtonDefinition button : definition.buttons()) {
            if (button.role() == ButtonDefinition.Role.PREVIOUS && holder.page() <= 0) {
                continue;
            }
            if (button.role() == ButtonDefinition.Role.NEXT && holder.page() >= definition.pageCount() - 1) {
                continue;
            }
            ItemStack icon = icons.render(button.icon(), player, pageVars);
            for (int slot : button.slots()) {
                inventory.setItem(slot, icon.clone());
                holder.bindings().put(slot, new MenuHolder.Binding(null, button, 0.0, 0.0));
            }
        }
    }

    private void renderContent(MenuHolder holder, Player player, Inventory inventory, ShopMenuDefinition definition) {
        List<Integer> slots = definition.contentSlots();
        int start = holder.page() * definition.pageSize();
        for (int i = 0; i < slots.size(); i++) {
            int index = start + i;
            if (index >= definition.itemIds().size()) {
                break;
            }
            Optional<ShopItem> item = catalog.get().item(definition.itemIds().get(index));
            if (item.isEmpty()) {
                continue;
            }
            Optional<ItemStack> icon = items.icon(item.get());
            if (icon.isEmpty()) {
                continue;
            }
            PriceQuote quote = prices.quote(item.get());
            ItemStack stack = icon.get();
            appendLore(stack, item.get(), quote, holder, player);
            inventory.setItem(slots.get(i), stack);
            holder.bindings().put(slots.get(i), new MenuHolder.Binding(item.get(), null, quote.buy(), quote.sell()));
        }
    }

    private void appendLore(ItemStack stack, ShopItem item, PriceQuote quote, MenuHolder holder, Player player) {
        PluginSettings.ShopSettings shop = settings.get().shop();
        EconomyKey key = item.economy();
        int digits = economy.fractionDigits(key);
        int quantity = holder.quantity();
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("item", item.displayName());
        vars.put("buy_price", economy.format(key, quote.buy()));
        vars.put("sell_price", economy.format(key, quote.sell()));
        vars.put("buy_total", economy.format(key, prices.total(quote.buy(), quantity, digits)));
        vars.put("sell_total", economy.format(key, prices.total(quote.sell(), quantity, digits)));
        vars.put("stock", String.valueOf(quote.stock()));
        vars.put("stock_target", String.valueOf(item.stock().target()));
        vars.put("trend", Numbers.percent(quote.multiplier()));
        vars.put("quantity", String.valueOf(quantity));
        List<String> lines = new ArrayList<>();
        if (item.buyable()) {
            lines.addAll(shop.buyLore());
        }
        if (item.sellable()) {
            lines.addAll(shop.sellLore());
        }
        if (stock.tracked(item)) {
            lines.addAll(shop.stockLore());
        }
        if (quote.dynamicActive()) {
            lines.addAll(shop.trendLore());
        }
        lines.addAll(shop.quantityLore());
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return;
        }
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        PlaceholderApplier applier = placeholders.get();
        for (String line : lines) {
            lore.add(Text.item(applier.apply(player, Text.apply(line, vars))));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
    }
}
