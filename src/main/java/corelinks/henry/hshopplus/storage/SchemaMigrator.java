package corelinks.henry.hshopplus.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.logging.Logger;

public final class SchemaMigrator {

    private record Migration(int version, List<String> statements) {
    }

    private static final List<Migration> MIGRATIONS = List.of(new Migration(1, List.of(
            "CREATE TABLE shop_items (item_id TEXT PRIMARY KEY, shop_id TEXT NOT NULL, provider TEXT NOT NULL, "
                    + "currency TEXT NOT NULL, base_buy REAL NOT NULL, base_sell REAL NOT NULL, updated_at INTEGER NOT NULL)",
            "CREATE TABLE virtual_stock (item_id TEXT PRIMARY KEY, stock INTEGER NOT NULL, updated_at INTEGER NOT NULL)",
            "CREATE TABLE market_statistics (item_id TEXT PRIMARY KEY, total_purchased INTEGER NOT NULL DEFAULT 0, "
                    + "total_sold INTEGER NOT NULL DEFAULT 0, window_purchased INTEGER NOT NULL DEFAULT 0, "
                    + "window_sold INTEGER NOT NULL DEFAULT 0, ema REAL NOT NULL DEFAULT 0, "
                    + "multiplier REAL NOT NULL DEFAULT 1, base_buy_override REAL, base_sell_override REAL, "
                    + "last_transaction_at INTEGER NOT NULL DEFAULT 0, updated_at INTEGER NOT NULL)",
            "CREATE TABLE transactions (id TEXT PRIMARY KEY, actor_uuid TEXT NOT NULL, item_id TEXT NOT NULL, "
                    + "type TEXT NOT NULL, source TEXT NOT NULL, quantity INTEGER NOT NULL, "
                    + "impact_quantity INTEGER NOT NULL, unit_price REAL NOT NULL, total_price REAL NOT NULL, "
                    + "provider TEXT NOT NULL, currency TEXT NOT NULL, status TEXT NOT NULL, "
                    + "created_at INTEGER NOT NULL, completed_at INTEGER)",
            "CREATE INDEX idx_transactions_item ON transactions(item_id, created_at)",
            "CREATE INDEX idx_transactions_actor ON transactions(actor_uuid, created_at)",
            "CREATE INDEX idx_transactions_status ON transactions(status)",
            "CREATE TABLE price_history (id INTEGER PRIMARY KEY AUTOINCREMENT, item_id TEXT NOT NULL, "
                    + "previous_buy REAL NOT NULL, new_buy REAL NOT NULL, previous_sell REAL NOT NULL, "
                    + "new_sell REAL NOT NULL, multiplier REAL NOT NULL, stock INTEGER NOT NULL, "
                    + "supply INTEGER NOT NULL, demand INTEGER NOT NULL, demand_indicator REAL NOT NULL, "
                    + "created_at INTEGER NOT NULL)",
            "CREATE INDEX idx_price_history_item ON price_history(item_id, created_at)",
            "CREATE TABLE scheduler_state (state_key TEXT PRIMARY KEY, state_value TEXT NOT NULL)")));

    private final Logger logger;

    public SchemaMigrator(Logger logger) {
        this.logger = logger;
    }

    public void migrate(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS schema_version (version INTEGER PRIMARY KEY, applied_at INTEGER NOT NULL)");
        }
        int current = 0;
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
            if (result.next()) {
                current = result.getInt(1);
            }
        }
        for (Migration migration : MIGRATIONS) {
            if (migration.version() <= current) {
                continue;
            }
            try (Statement statement = connection.createStatement()) {
                for (String sql : migration.statements()) {
                    statement.execute(sql);
                }
            }
            try (PreparedStatement insert = connection.prepareStatement("INSERT INTO schema_version (version, applied_at) VALUES (?, ?)")) {
                insert.setInt(1, migration.version());
                insert.setLong(2, System.currentTimeMillis());
                insert.executeUpdate();
            }
            logger.info("Applied database migration to schema version " + migration.version());
        }
    }
}
