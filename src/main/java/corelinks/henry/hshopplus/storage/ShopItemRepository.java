package corelinks.henry.hshopplus.storage;

import corelinks.henry.hshopplus.shop.ShopItem;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collection;

public final class ShopItemRepository {

    public void upsertAll(Connection connection, Collection<ShopItem> items) throws SQLException {
        String sql = "INSERT INTO shop_items (item_id, shop_id, provider, currency, base_buy, base_sell, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT(item_id) DO UPDATE SET shop_id = excluded.shop_id, "
                + "provider = excluded.provider, currency = excluded.currency, base_buy = excluded.base_buy, "
                + "base_sell = excluded.base_sell, updated_at = excluded.updated_at";
        long now = System.currentTimeMillis();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (ShopItem item : items) {
                statement.setString(1, item.id());
                statement.setString(2, item.shopId());
                statement.setString(3, item.economy().provider());
                statement.setString(4, item.economy().currency());
                statement.setDouble(5, item.baseBuy());
                statement.setDouble(6, item.baseSell());
                statement.setLong(7, now);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }
}
