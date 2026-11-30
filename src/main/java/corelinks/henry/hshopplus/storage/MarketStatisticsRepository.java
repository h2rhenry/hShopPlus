package corelinks.henry.hshopplus.storage;

import corelinks.henry.hshopplus.dynamic.MarketState;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public final class MarketStatisticsRepository {

    public Map<String, MarketState> loadAll(Connection connection, Map<String, Long> stocks) throws SQLException {
        Map<String, MarketState> states = new HashMap<>();
        String sql = "SELECT item_id, total_purchased, total_sold, window_purchased, window_sold, ema, multiplier, "
                + "base_buy_override, base_sell_override, last_transaction_at FROM market_statistics";
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                String itemId = result.getString("item_id");
                double buyOverride = result.getDouble("base_buy_override");
                if (result.wasNull()) {
                    buyOverride = Double.NaN;
                }
                double sellOverride = result.getDouble("base_sell_override");
                if (result.wasNull()) {
                    sellOverride = Double.NaN;
                }
                states.put(itemId, new MarketState(itemId, stocks.getOrDefault(itemId, 0L), result.getDouble("ema"),
                        result.getDouble("multiplier"), buyOverride, sellOverride, result.getLong("window_purchased"),
                        result.getLong("window_sold"), result.getLong("total_purchased"), result.getLong("total_sold"),
                        result.getLong("last_transaction_at")));
            }
        }
        return states;
    }

    public void upsertAll(Connection connection, Collection<MarketState> states) throws SQLException {
        String sql = "INSERT INTO market_statistics (item_id, total_purchased, total_sold, window_purchased, window_sold, "
                + "ema, multiplier, base_buy_override, base_sell_override, last_transaction_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT(item_id) DO UPDATE SET "
                + "total_purchased = excluded.total_purchased, total_sold = excluded.total_sold, "
                + "window_purchased = excluded.window_purchased, window_sold = excluded.window_sold, "
                + "ema = excluded.ema, multiplier = excluded.multiplier, "
                + "base_buy_override = excluded.base_buy_override, base_sell_override = excluded.base_sell_override, "
                + "last_transaction_at = excluded.last_transaction_at, updated_at = excluded.updated_at";
        long now = System.currentTimeMillis();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (MarketState state : states) {
                statement.setString(1, state.itemId());
                statement.setLong(2, state.totalPurchased());
                statement.setLong(3, state.totalSold());
                statement.setLong(4, state.windowPurchased());
                statement.setLong(5, state.windowSold());
                statement.setDouble(6, state.ema());
                statement.setDouble(7, state.multiplier());
                if (state.hasBuyOverride()) {
                    statement.setDouble(8, state.baseBuyOverride());
                } else {
                    statement.setNull(8, Types.REAL);
                }
                if (state.hasSellOverride()) {
                    statement.setDouble(9, state.baseSellOverride());
                } else {
                    statement.setNull(9, Types.REAL);
                }
                statement.setLong(10, state.lastTransactionAt());
                statement.setLong(11, now);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }
}
