package corelinks.henry.hshopplus.storage;

import corelinks.henry.hshopplus.dynamic.MarketState;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class StockRepository {

    public Map<String, Long> loadAll(Connection connection) throws SQLException {
        Map<String, Long> stocks = new HashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT item_id, stock FROM virtual_stock")) {
            while (result.next()) {
                stocks.put(result.getString(1), result.getLong(2));
            }
        }
        return stocks;
    }

    public void upsertAll(Connection connection, Collection<MarketState> states) throws SQLException {
        String sql = "INSERT INTO virtual_stock (item_id, stock, updated_at) VALUES (?, ?, ?) "
                + "ON CONFLICT(item_id) DO UPDATE SET stock = excluded.stock, updated_at = excluded.updated_at";
        long now = System.currentTimeMillis();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (MarketState state : states) {
                statement.setString(1, state.itemId());
                statement.setLong(2, state.stock());
                statement.setLong(3, now);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }
}
