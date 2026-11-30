package corelinks.henry.hshopplus.economy;

import corelinks.henry.hshopplus.util.Numbers;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class EconomyRegistry {

    private static final int FALLBACK_DIGITS = 2;

    private final Map<String, EconomyProvider> providers = new ConcurrentHashMap<>();

    public void register(EconomyProvider provider) {
        providers.put(provider.id().toUpperCase(Locale.ROOT), provider);
    }

    public Optional<EconomyProvider> find(String providerId) {
        return Optional.ofNullable(providers.get(providerId.toUpperCase(Locale.ROOT)));
    }

    public Collection<EconomyProvider> all() {
        return providers.values();
    }

    public Optional<String> problem(EconomyKey key) {
        EconomyProvider provider = providers.get(key.provider());
        if (provider == null) {
            return Optional.of("economy provider " + key.provider() + " is not installed or not registered");
        }
        if (!provider.isAvailable()) {
            return Optional.of("economy provider " + key.provider() + " is currently unavailable");
        }
        if (!provider.supportsCurrency(key.currency())) {
            return Optional.of("currency '" + key.currency() + "' is not supported by " + key.provider());
        }
        return Optional.empty();
    }

    public Optional<EconomyProvider> resolve(EconomyKey key) {
        if (problem(key).isPresent()) {
            return Optional.empty();
        }
        return Optional.ofNullable(providers.get(key.provider()));
    }

    public int fractionDigits(EconomyKey key) {
        return resolve(key).map(provider -> provider.fractionDigits(key.currency())).orElse(FALLBACK_DIGITS);
    }

    public String format(EconomyKey key, double amount) {
        return resolve(key)
                .map(provider -> provider.format(key.currency(), amount))
                .orElseGet(() -> Numbers.grouped(amount, FALLBACK_DIGITS));
    }
}
