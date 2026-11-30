package corelinks.henry.hshopplus.admin;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class AdminHolder implements InventoryHolder {

    public enum View {
        OVERVIEW(27), MARKET(54), ITEM(36), HISTORY(54), SETTINGS(27);

        private final int size;

        View(int size) {
            this.size = size;
        }

        public int size() {
            return size;
        }
    }

    private final View view;
    private final int page;
    private final String itemId;
    private final Map<Integer, String> slotItems = new HashMap<>();
    private Inventory inventory;

    public AdminHolder(View view, int page, String itemId) {
        this.view = view;
        this.page = page;
        this.itemId = itemId;
    }

    public void attach(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public View view() {
        return view;
    }

    public int page() {
        return page;
    }

    public String itemId() {
        return itemId;
    }

    public Map<Integer, String> slotItems() {
        return slotItems;
    }
}
