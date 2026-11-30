package corelinks.henry.hshopplus.economy.provider;

import corelinks.henry.hshopplus.economy.EconomyProvider;
import corelinks.henry.hshopplus.economy.EconomyResult;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;

public final class CoinsEngineEconomyProvider implements EconomyProvider {

    private static final String API_CLASS = "su.nightexpress.coinsengine.api.CoinsEngineAPI";
    private static final String CURRENCY_CLASS = "su.nightexpress.coinsengine.api.currency.Currency";
    private static final double TOLERANCE = 1.0E-6;

    private final Logger logger;
    private final Method getCurrency;
    private final Method getBalance;
    private final Method addBalance;
    private final Method removeBalance;
    private final Method formatMethod;

    private CoinsEngineEconomyProvider(Logger logger, Method getCurrency, Method getBalance, Method addBalance,
                                       Method removeBalance, Method formatMethod) {
        this.logger = logger;
        this.getCurrency = getCurrency;
        this.getBalance = getBalance;
        this.addBalance = addBalance;
        this.removeBalance = removeBalance;
        this.formatMethod = formatMethod;
    }

    public static CoinsEngineEconomyProvider create(Logger logger) throws ReflectiveOperationException {
        Class<?> api = Class.forName(API_CLASS);
        Class<?> currency = Class.forName(CURRENCY_CLASS);
        return new CoinsEngineEconomyProvider(
                logger,
                api.getMethod("getCurrency", String.class),
                api.getMethod("getBalance", UUID.class, currency),
                api.getMethod("addBalance", UUID.class, currency, double.class),
                api.getMethod("removeBalance", UUID.class, currency, double.class),
                currency.getMethod("format", double.class));
    }

    @Override
    public String id() {
        return "COINSENGINE";
    }

    @Override
    public boolean isAvailable() {
        return Bukkit.getPluginManager().isPluginEnabled("CoinsEngine");
    }

    @Override
    public boolean supportsCurrency(String currency) {
        return isAvailable() && currencyObject(currency) != null;
    }

    @Override
    public int fractionDigits(String currency) {
        return 2;
    }

    @Override
    public double balance(UUID playerId, String currency) {
        Object currencyObject = currencyObject(currency);
        if (currencyObject == null) {
            return 0.0;
        }
        try {
            return ((Number) getBalance.invoke(null, playerId, currencyObject)).doubleValue();
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logFailure("balance lookup", exception);
            return 0.0;
        }
    }

    @Override
    public EconomyResult withdraw(UUID playerId, String currency, double amount) {
        Object currencyObject = currencyObject(currency);
        if (currencyObject == null) {
            return EconomyResult.failure("unknown CoinsEngine currency " + currency);
        }
        double before = balance(playerId, currency);
        if (before + TOLERANCE < amount) {
            return EconomyResult.failure("insufficient funds");
        }
        try {
            removeBalance.invoke(null, playerId, currencyObject, amount);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logFailure("withdrawal", exception);
            return EconomyResult.failure("CoinsEngine withdrawal failed");
        }
        double after = balance(playerId, currency);
        return before - after + TOLERANCE >= amount ? EconomyResult.ok() : EconomyResult.failure("CoinsEngine did not apply the withdrawal");
    }

    @Override
    public EconomyResult deposit(UUID playerId, String currency, double amount) {
        Object currencyObject = currencyObject(currency);
        if (currencyObject == null) {
            return EconomyResult.failure("unknown CoinsEngine currency " + currency);
        }
        double before = balance(playerId, currency);
        try {
            addBalance.invoke(null, playerId, currencyObject, amount);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logFailure("deposit", exception);
            return EconomyResult.failure("CoinsEngine deposit failed");
        }
        double after = balance(playerId, currency);
        return after - before + TOLERANCE >= amount ? EconomyResult.ok() : EconomyResult.failure("CoinsEngine did not apply the deposit");
    }

    @Override
    public String format(String currency, double amount) {
        Object currencyObject = currencyObject(currency);
        if (currencyObject == null) {
            return String.format(Locale.US, "%.2f", amount);
        }
        try {
            return String.valueOf(formatMethod.invoke(currencyObject, amount));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return String.format(Locale.US, "%.2f", amount);
        }
    }

    private Object currencyObject(String currency) {
        try {
            return getCurrency.invoke(null, currency.toLowerCase(Locale.ROOT));
        } catch (InvocationTargetException | IllegalAccessException | RuntimeException exception) {
            return null;
        }
    }

    private void logFailure(String action, Exception exception) {
        logger.log(Level.WARNING, "CoinsEngine " + action + " failed", exception);
    }
}
