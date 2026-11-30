package corelinks.henry.hshopplus.storage;

import corelinks.henry.hshopplus.config.PluginSettings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

public final class BackupService {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Database database;
    private final Path directory;
    private final Supplier<PluginSettings.BackupSettings> settings;
    private final ScheduledExecutorService scheduler;
    private final Logger logger;
    private ScheduledFuture<?> task;

    public BackupService(Database database, Path directory, Supplier<PluginSettings.BackupSettings> settings,
                         ScheduledExecutorService scheduler, Logger logger) {
        this.database = database;
        this.directory = directory;
        this.settings = settings;
        this.scheduler = scheduler;
        this.logger = logger;
    }

    public void start() {
        PluginSettings.BackupSettings current = settings.get();
        if (!current.enabled()) {
            return;
        }
        if (current.onStartup()) {
            backupNow();
        }
        long period = TimeUnit.HOURS.toMinutes(current.intervalHours());
        task = scheduler.scheduleAtFixedRate(() -> {
            if (settings.get().enabled()) {
                backupNow();
            }
        }, period, period, TimeUnit.MINUTES);
    }

    public void stop() {
        if (task != null) {
            task.cancel(false);
        }
    }

    public CompletableFuture<Path> backupNow() {
        Path target = directory.resolve("economy-" + LocalDateTime.now().format(FORMAT) + ".db");
        return database.read(connection -> {
            try {
                Files.createDirectories(directory);
                try (Statement statement = connection.createStatement()) {
                    statement.execute("VACUUM INTO '" + target.toAbsolutePath().toString().replace("'", "''") + "'");
                }
                prune();
            } catch (IOException exception) {
                throw new java.sql.SQLException(exception);
            }
            return target;
        }).whenComplete((path, failure) -> {
            if (failure != null) {
                logger.log(Level.WARNING, "Database backup failed", failure.getCause() == null ? failure : failure.getCause());
            } else {
                logger.info("Database backup written to " + path.getFileName());
            }
        });
    }

    private void prune() throws java.sql.SQLException {
        int keep = settings.get().maxBackups();
        try (Stream<Path> files = Files.list(directory)) {
            List<Path> backups = files.filter(path -> path.getFileName().toString().startsWith("economy-"))
                    .sorted(Comparator.comparing((Path path) -> path.toFile().lastModified()).reversed())
                    .toList();
            for (int i = keep; i < backups.size(); i++) {
                Files.deleteIfExists(backups.get(i));
            }
        } catch (IOException exception) {
            throw new java.sql.SQLException(exception);
        }
    }
}
