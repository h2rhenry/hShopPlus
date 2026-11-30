package corelinks.henry.hshopplus.economy;

import java.util.UUID;

public interface EconomyProvider {

    String id();

    boolean isAvailable();

    boolean supportsCurrency(String currency);

    int fractionDigits(String currency);

    double balance(UUID playerId, String currency);

    EconomyResult withdraw(UUID playerId, String currency, double amount);

    EconomyResult deposit(UUID playerId, String currency, double amount);

    String format(String currency, double amount);
}
