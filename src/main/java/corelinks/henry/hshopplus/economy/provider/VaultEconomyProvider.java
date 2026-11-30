package corelinks.henry.hshopplus.economy.provider;

import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.economy.EconomyProvider;
import corelinks.henry.hshopplus.economy.EconomyResult;
import java.util.Optional;
import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class VaultEconomyProvider implements EconomyProvider {

    @Override
    public String id() {
        return "VAULT";
    }

    @Override
    public boolean isAvailable() {
        return economy().isPresent();
    }

    @Override
    public boolean supportsCurrency(String currency) {
        return EconomyKey.DEFAULT_CURRENCY.equalsIgnoreCase(currency);
    }

    @Override
    public int fractionDigits(String currency) {
        return economy().map(Economy::fractionalDigits).filter(digits -> digits >= 0).orElse(2);
    }

    @Override
    public double balance(UUID playerId, String currency) {
        return economy().map(economy -> economy.getBalance(player(playerId))).orElse(0.0);
    }

    @Override
    public EconomyResult withdraw(UUID playerId, String currency, double amount) {
        Optional<Economy> economy = economy();
        if (economy.isEmpty()) {
            return EconomyResult.failure("Vault economy unavailable");
        }
        OfflinePlayer player = player(playerId);
        if (!economy.get().has(player, amount)) {
            return EconomyResult.failure("insufficient funds");
        }
        EconomyResponse response = economy.get().withdrawPlayer(player, amount);
        return response.transactionSuccess() ? EconomyResult.ok() : EconomyResult.failure(response.errorMessage);
    }

    @Override
    public EconomyResult deposit(UUID playerId, String currency, double amount) {
        Optional<Economy> economy = economy();
        if (economy.isEmpty()) {
            return EconomyResult.failure("Vault economy unavailable");
        }
        EconomyResponse response = economy.get().depositPlayer(player(playerId), amount);
        return response.transactionSuccess() ? EconomyResult.ok() : EconomyResult.failure(response.errorMessage);
    }

    @Override
    public String format(String currency, double amount) {
        return economy().map(economy -> economy.format(amount)).orElse(String.valueOf(amount));
    }

    private static OfflinePlayer player(UUID playerId) {
        return Bukkit.getOfflinePlayer(playerId);
    }

    private static Optional<Economy> economy() {
        RegisteredServiceProvider<Economy> registration = Bukkit.getServicesManager().getRegistration(Economy.class);
        return registration == null ? Optional.empty() : Optional.ofNullable(registration.getProvider());
    }
}
