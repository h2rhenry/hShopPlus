package corelinks.henry.hshopplus.transaction;

import corelinks.henry.hshopplus.api.ShopTransactionEvent;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;

public final class TransactionEvents {

    private TransactionEvents() {
    }

    public static void fire(Logger logger, ShopTransactionEvent event) {
        try {
            Bukkit.getPluginManager().callEvent(event);
        } catch (RuntimeException exception) {
            logger.log(Level.WARNING, "A ShopTransactionEvent listener threw an exception", exception);
        }
    }
}
