package corelinks.henry.hshopplus.transaction;

import java.util.UUID;

public record TransactionRecord(UUID id, UUID actorId, String itemId, TransactionType type, TransactionSource source,
                                int quantity, int impactQuantity, double unitPrice, double totalPrice,
                                String provider, String currency, long createdAt) {

    public static final UUID CONSOLE = new UUID(0L, 0L);
}
