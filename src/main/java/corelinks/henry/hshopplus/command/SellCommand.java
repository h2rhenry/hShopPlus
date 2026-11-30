package corelinks.henry.hshopplus.command;

import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.sell.SellGuiManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class SellCommand implements CommandExecutor {

    private final SellGuiManager sellGui;
    private final Messages messages;

    public SellCommand(SellGuiManager sellGui, Messages messages) {
        this.sellGui = sellGui;
        this.messages = messages;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String @NotNull [] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "command.player-only");
            return true;
        }
        sellGui.open(player);
        return true;
    }
}
