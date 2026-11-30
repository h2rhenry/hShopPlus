package corelinks.henry.hshopplus.storage;

import corelinks.henry.hshopplus.dynamic.PriceHistoryEntry;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class PriceHistoryRepository {

    public void insertAll(Connection connection, List<PriceHistoryEntry> entries) throws SQLException {
        String sql = "INSERT INTO price_history (item_id, previous_buy, new_buy, previous_sell, new_sell, multiplier, "
                + "stock, supply, demand, demand_indicator, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (PriceHistoryEntry entry : entries) {
                statement.setString(1, entry.itemId());
                statement.setDouble(2, entry.previousBuy());
                statement.setDouble(3, entry.newBuy());
                statement.setDouble(4, entry.previousSell());
                statement.setDouble(5, entry.newSell());
                statement.setDouble(6, entry.multiplier());
                statement.setLong(7, entry.stock());
                statement.setLong(8, entry.supply());
                statement.setLong(9, entry.demand());
                statement.setDouble(10, entry.demandIndicator());
                statement.setLong(11, entry.timestamp());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    public List<PriceHistoryEntry> recent(Connection connection, String itemId, int limit) throws SQLException {
        List<PriceHistoryEntry> entries = new ArrayList<>();
        String sql = "SELECT * FROM price_history WHERE item_id = ? ORDER BY created_at DESC, id DESC LIMIT ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, itemId);
            statement.setInt(2, limit);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    entries.add(new PriceHistoryEntry(result.getString("item_id"), result.getDouble("previous_buy"),
                            result.getDouble("new_buy"), result.getDouble("previous_sell"), result.getDouble("new_sell"),
                            result.getDouble("multiplier"), result.getLong("stock"), result.getLong("supply"),
                            result.getLong("demand"), result.getDouble("demand_indicator"), result.getLong("created_at")));
                }
            }
        }
        return entries;
    }

    public int deleteOlderThan(Connection connection, long timestamp) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM price_history WHERE created_at < ?")) {
            statement.setLong(1, timestamp);
            return statement.executeUpdate();
        }
    }
}
