package corelinks.henry.hshopplus.economy.provider;

import corelinks.henry.hshopplus.economy.EconomyProvider;
import corelinks.henry.hshopplus.economy.EconomyResult;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;

public final class PlayerPointsEconomyProvider implements EconomyProvider {

    private static final String PLUGIN_CLASS = "org.black_ixx.playerpoints.PlayerPoints";
    private static final String API_CLASS = "org.black_ixx.playerpoints.PlayerPointsAPI";

    private final Logger logger;
    private final Method getInstance;
    private final Method getApi;
    private final Method look;
    private final Method give;
    private final Method take;

    private PlayerPointsEconomyProvider(Logger logger, Method getInstance, Method getApi, Method look, Method give,
                                        Method take) {
        this.logger = logger;
        this.getInstance = getInstance;
        this.getApi = getApi;
        this.look = look;
        this.give = give;
        this.take = take;
    }

    public static PlayerPointsEconomyProvider create(Logger logger) throws ReflectiveOperationException {
        Class<?> plugin = Class.forName(PLUGIN_CLASS);
        Class<?> api = Class.forName(API_CLASS);
        return new PlayerPointsEconomyProvider(logger, plugin.getMethod("getInstance"), plugin.getMethod("getAPI"),
                api.getMethod("look", UUID.class), api.getMethod("give", UUID.class, int.class),
                api.getMethod("take", UUID.class, int.class));
    }

    @Override
    public String id() {
        return "PLAYERPOINTS";
    }

    @Override
    public boolean isAvailable() {
        return api() != null;
    }

    @Override
    public boolean supportsCurrency(String currency) {
        String normalized = currency.toLowerCase(Locale.ROOT);
        return normalized.equals("points") || normalized.equals("default");
    }

    @Override
    public int fractionDigits(String currency) {
        return 0;
    }

    @Override
    public double balance(UUID playerId, String currency) {
        Object api = api();
        if (api == null) {
            return 0.0;
        }
        try {
            return ((Number) look.invoke(api, playerId)).doubleValue();
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logger.log(Level.WARNING, "PlayerPoints balance lookup failed", exception);
            return 0.0;
        }
    }

    @Override
    public EconomyResult withdraw(UUID playerId, String currency, double amount) {
        Object api = api();
        int points = wholePoints(amount);
        if (api == null) {
            return EconomyResult.failure("PlayerPoints unavailable");
        }
        if (points < 0) {
            return EconomyResult.failure("PlayerPoints only supports whole amounts");
        }
        if (balance(playerId, currency) < points) {
            return EconomyResult.failure("insufficient funds");
        }
        return invoke(take, api, playerId, points) ? EconomyResult.ok() : EconomyResult.failure("PlayerPoints rejected the withdrawal");
    }

    @Override
    public EconomyResult deposit(UUID playerId, String currency, double amount) {
        Object api = api();
        int points = wholePoints(amount);
        if (api == null) {
            return EconomyResult.failure("PlayerPoints unavailable");
        }
        if (points < 0) {
            return EconomyResult.failure("PlayerPoints only supports whole amounts");
        }
        return invoke(give, api, playerId, points) ? EconomyResult.ok() : EconomyResult.failure("PlayerPoints rejected the deposit");
    }

    @Override
    public String format(String currency, double amount) {
        return Math.round(amount) + " Points";
    }

    private boolean invoke(Method method, Object api, UUID playerId, int points) {
        try {
            return Boolean.TRUE.equals(method.invoke(api, playerId, points));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logger.log(Level.WARNING, "PlayerPoints call failed", exception);
            return false;
        }
    }

    private static int wholePoints(double amount) {
        long rounded = Math.round(amount);
        if (Math.abs(rounded - amount) > 1.0E-9 || rounded < 0 || rounded > Integer.MAX_VALUE) {
            return -1;
        }
        return (int) rounded;
    }

    private Object api() {
        if (!Bukkit.getPluginManager().isPluginEnabled("PlayerPoints")) {
            return null;
        }
        try {
            Object plugin = getInstance.invoke(null);
            return plugin == null ? null : getApi.invoke(plugin);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return null;
        }
    }
}
