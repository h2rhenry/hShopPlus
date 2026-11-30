package corelinks.henry.hshopplus.api;

import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.transaction.TransactionType;
import java.util.UUID;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

public final class ShopTransactionEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final String itemId;
    private final TransactionType type;
    private final int quantity;
    private final double unitPrice;
    private final double totalPrice;
    private final EconomyKey economy;

    public ShopTransactionEvent(UUID playerId, String itemId, TransactionType type, int quantity, double unitPrice,
                                double totalPrice, EconomyKey economy) {
        this.playerId = playerId;
        this.itemId = itemId;
        this.type = type;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalPrice = totalPrice;
        this.economy = economy;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getItemId() {
        return itemId;
    }

    public TransactionType getType() {
        return type;
    }

    public int getQuantity() {
        return quantity;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    public double getTotalPrice() {
        return totalPrice;
    }

    public EconomyKey getEconomy() {
        return economy;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
