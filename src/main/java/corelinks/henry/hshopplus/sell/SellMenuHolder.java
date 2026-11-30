package corelinks.henry.hshopplus.sell;

import java.util.UUID;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

public final class SellMenuHolder implements InventoryHolder {

    public enum Scope {
        GUI, INVENTORY, SLOT
    }

    public record Pending(Scope scope, int slot, SellSnapshot snapshot) {
    }

    private final UUID viewerId;
    private Inventory inventory;
    private SellSnapshot displayed = new SellSnapshot(java.util.Map.of(), java.util.Map.of(), 0.0);
    private Pending pending;
    private boolean returned;

    public SellMenuHolder(UUID viewerId) {
        this.viewerId = viewerId;
    }

    public void attach(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public UUID viewerId() {
        return viewerId;
    }

    public SellSnapshot displayed() {
        return displayed;
    }

    public void setDisplayed(SellSnapshot displayed) {
        this.displayed = displayed;
    }

    public Pending pending() {
        return pending;
    }

    public void setPending(Pending pending) {
        this.pending = pending;
    }

    public boolean markReturned() {
        boolean first = !returned;
        returned = true;
        return first;
    }
}
