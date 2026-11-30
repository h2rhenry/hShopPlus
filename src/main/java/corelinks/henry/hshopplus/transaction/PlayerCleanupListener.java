package corelinks.henry.hshopplus.transaction;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerCleanupListener implements Listener {

    private final TransactionLimiter limiter;
    private final TransactionLocks locks;

    public PlayerCleanupListener(TransactionLimiter limiter, TransactionLocks locks) {
        this.limiter = limiter;
        this.locks = locks;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        limiter.forget(event.getPlayer().getUniqueId());
        locks.unlock(event.getPlayer().getUniqueId());
    }
}
