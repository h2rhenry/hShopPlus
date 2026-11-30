package corelinks.henry.hshopplus.storage;

import corelinks.henry.hshopplus.transaction.TransactionRecord;
import corelinks.henry.hshopplus.transaction.TransactionSource;
import corelinks.henry.hshopplus.transaction.TransactionStatus;
import corelinks.henry.hshopplus.transaction.TransactionType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class TransactionRepository {

    public void insert(Connection connection, TransactionRecord record, TransactionStatus status) throws SQLException {
        String sql = "INSERT INTO transactions (id, actor_uuid, item_id, type, source, quantity, impact_quantity, "
                + "unit_price, total_price, provider, currency, status, created_at, completed_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, record.id().toString());
            statement.setString(2, record.actorId().toString());
            statement.setString(3, record.itemId());
            statement.setString(4, record.type().name());
            statement.setString(5, record.source().name());
            statement.setInt(6, record.quantity());
            statement.setInt(7, record.impactQuantity());
            statement.setDouble(8, record.unitPrice());
            statement.setDouble(9, record.totalPrice());
            statement.setString(10, record.provider());
            statement.setString(11, record.currency());
            statement.setString(12, status.name());
            statement.setLong(13, record.createdAt());
            if (status == TransactionStatus.PENDING) {
                statement.setNull(14, java.sql.Types.INTEGER);
            } else {
                statement.setLong(14, System.currentTimeMillis());
            }
            statement.executeUpdate();
        }
    }

    public void updateStatus(Connection connection, UUID id, TransactionStatus status) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("UPDATE transactions SET status = ?, completed_at = ? WHERE id = ?")) {
            statement.setString(1, status.name());
            statement.setLong(2, System.currentTimeMillis());
            statement.setString(3, id.toString());
            statement.executeUpdate();
        }
    }

    public List<TransactionRecord> markInterrupted(Connection connection) throws SQLException {
        List<TransactionRecord> interrupted = new ArrayList<>();
        try (PreparedStatement select = connection.prepareStatement("SELECT * FROM transactions WHERE status = 'PENDING'");
             ResultSet result = select.executeQuery()) {
            while (result.next()) {
                interrupted.add(map(result));
            }
        }
        if (!interrupted.isEmpty()) {
            try (PreparedStatement update = connection.prepareStatement("UPDATE transactions SET status = 'INTERRUPTED', completed_at = ? WHERE status = 'PENDING'")) {
                update.setLong(1, System.currentTimeMillis());
                update.executeUpdate();
            }
        }
        return interrupted;
    }

    public List<TransactionRecord> recent(Connection connection, String itemId, int limit) throws SQLException {
        List<TransactionRecord> records = new ArrayList<>();
        String sql = "SELECT * FROM transactions WHERE item_id = ? AND status = 'COMMITTED' ORDER BY created_at DESC LIMIT ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, itemId);
            statement.setInt(2, limit);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    records.add(map(result));
                }
            }
        }
        return records;
    }

    private TransactionRecord map(ResultSet result) throws SQLException {
        return new TransactionRecord(UUID.fromString(result.getString("id")), UUID.fromString(result.getString("actor_uuid")),
                result.getString("item_id"), TransactionType.valueOf(result.getString("type")),
                TransactionSource.valueOf(result.getString("source")), result.getInt("quantity"),
                result.getInt("impact_quantity"), result.getDouble("unit_price"), result.getDouble("total_price"),
                result.getString("provider"), result.getString("currency"), result.getLong("created_at"));
    }
}
