package corelinks.henry.hshopplus.config;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public final class ConfigIssues {

    private final List<String> messages = new ArrayList<>();

    public void warn(String context, String message) {
        messages.add(context + ": " + message);
    }

    public int size() {
        return messages.size();
    }

    public void log(Logger logger) {
        for (String message : messages) {
            logger.warning(message);
        }
    }
}
