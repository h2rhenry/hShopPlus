package corelinks.henry.hshopplus.menu;

import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.sell.SellService;
import corelinks.henry.hshopplus.sell.SellSource;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.transaction.TradeResult;
import corelinks.henry.hshopplus.transaction.TransactionService;
import corelinks.henry.hshopplus.util.SoundPlayer;
import org.bukkit.entity.Player;

public final class MenuTradeHandler {

    private final TransactionService transactions;
    private final SellService sells;
    private final Messages messages;
    private final SoundPlayer sounds;
    private final MenuManager menus;

    public MenuTradeHandler(TransactionService transactions, SellService sells, Messages messages, SoundPlayer sounds,
                            MenuManager menus) {
        this.transactions = transactions;
        this.sells = sells;
        this.messages = messages;
        this.sounds = sounds;
        this.menus = menus;
    }

    public void buy(Player player, MenuHolder holder, ShopItem item, int quantity, double expectedUnitPrice) {
        report(player, transactions.buy(player, item, quantity, expectedUnitPrice), "buy-success");
        menus.render(holder, player);
    }

    public void sell(Player player, MenuHolder holder, ShopItem item, int quantity, double expectedUnitPrice) {
        if (!item.sellable()) {
            report(player, TradeResult.failure(TradeResult.Outcome.NOT_SELLABLE, "item", item.displayName()), "sell-success");
            return;
        }
        SellSource source = sells.playerSource(player.getInventory(), item, quantity);
        TradeResult result = sells.execute(player, source, item.economy(), preview -> Double.isNaN(expectedUnitPrice)
                || preview.lines().size() == 1 && Double.compare(preview.lines().get(0).unitPrice(), expectedUnitPrice) == 0);
        report(player, result, "sell-success");
        menus.render(holder, player);
    }

    private void report(Player player, TradeResult result, String successSound) {
        messages.send(player, result.messageKey(), result.vars());
        sounds.play(player, result.isSuccess() ? successSound : "failure");
    }
}
