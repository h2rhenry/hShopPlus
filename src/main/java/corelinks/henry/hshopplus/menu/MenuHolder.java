package corelinks.henry.hshopplus.menu;

import corelinks.henry.hshopplus.shop.ButtonDefinition;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.shop.ShopMenuDefinition;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class MenuHolder implements InventoryHolder {

    public record Binding(ShopItem item, ButtonDefinition button, double shownBuy, double shownSell) {
    }

    private final ShopMenuDefinition definition;
    private final Map<Integer, Binding> bindings = new HashMap<>();
    private Inventory inventory;
    private int page;
    private int quantity;

    public MenuHolder(ShopMenuDefinition definition, int quantity) {
        this.definition = definition;
        this.quantity = quantity;
    }

    public void attach(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public ShopMenuDefinition definition() {
        return definition;
    }

    public Map<Integer, Binding> bindings() {
        return bindings;
    }

    public int page() {
        return page;
    }

    public void setPage(int page) {
        this.page = Math.max(0, Math.min(page, definition.pageCount() - 1));
    }

    public int quantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }
}
