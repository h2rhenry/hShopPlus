package corelinks.henry.hshopplus.transaction;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class AuditLog {

    private final Path file;
    private final ExecutorService executor;
    private final Logger logger;

    public AuditLog(Path file, ExecutorService executor, Logger logger) {
        this.file = file;
        this.executor = executor;
        this.logger = logger;
    }

    public void log(String category, String message) {
        String line = Instant.now() + " [" + category + "] " + message + System.lineSeparator();
        executor.execute(() -> {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException exception) {
                logger.log(Level.WARNING, "Could not write audit log", exception);
            }
        });
    }
}
