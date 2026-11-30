package corelinks.henry.hshopplus.storage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Database implements AutoCloseable {

    private final Path file;
    private final Logger logger;
    private final ExecutorService executor;
    private Connection connection;

    public Database(Path file, Logger logger) {
        this.file = file;
        this.logger = logger;
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "hShopPlus-Database");
            thread.setDaemon(false);
            return thread;
        });
    }

    public <T> CompletableFuture<T> read(SqlFunction<Connection, T> function) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return function.apply(connection());
            } catch (SQLException exception) {
                throw new CompletionException(exception);
            }
        }, executor);
    }

    public <T> CompletableFuture<T> write(SqlFunction<Connection, T> function) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return inTransaction(function);
            } catch (SQLException exception) {
                throw new CompletionException(exception);
            }
        }, executor);
    }

    public void writeLogged(String description, SqlFunction<Connection, ?> function) {
        write(function).exceptionally(failure -> {
            logger.log(Level.SEVERE, "Database write failed: " + description, failure.getCause() == null ? failure : failure.getCause());
            return null;
        });
    }

    public void execute(Runnable task) {
        executor.execute(task);
    }

    private <T> T inTransaction(SqlFunction<Connection, T> function) throws SQLException {
        Connection active = connection();
        active.setAutoCommit(false);
        try {
            T result = function.apply(active);
            active.commit();
            return result;
        } catch (SQLException | RuntimeException exception) {
            try {
                active.rollback();
            } catch (SQLException rollbackFailure) {
                logger.log(Level.SEVERE, "Rollback failed", rollbackFailure);
            }
            throw exception;
        } finally {
            active.setAutoCommit(true);
        }
    }

    private Connection connection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            try {
                Files.createDirectories(file.toAbsolutePath().getParent());
                Class.forName("org.sqlite.JDBC");
            } catch (Exception exception) {
                throw new SQLException("Unable to prepare SQLite driver or data folder", exception);
            }
            connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA journal_mode=WAL");
                statement.execute("PRAGMA synchronous=NORMAL");
                statement.execute("PRAGMA foreign_keys=ON");
                statement.execute("PRAGMA busy_timeout=5000");
            }
        }
        return connection;
    }

    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(20, TimeUnit.SECONDS)) {
                logger.warning("Database executor did not finish pending writes within 20 seconds");
                executor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException exception) {
            logger.log(Level.WARNING, "Failed to close database connection", exception);
        }
    }
}
