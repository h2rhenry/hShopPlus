package corelinks.henry.hshopplus.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public final class SchedulerStateRepository {

    public static final String LAST_UPDATE = "last_economy_update";

    public Optional<String> get(Connection connection, String key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT state_value FROM scheduler_state WHERE state_key = ?")) {
            statement.setString(1, key);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(result.getString(1)) : Optional.empty();
            }
        }
    }

    public void put(Connection connection, String key, String value) throws SQLException {
        String sql = "INSERT INTO scheduler_state (state_key, state_value) VALUES (?, ?) "
                + "ON CONFLICT(state_key) DO UPDATE SET state_value = excluded.state_value";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            statement.setString(2, value);
            statement.executeUpdate();
        }
    }
}
