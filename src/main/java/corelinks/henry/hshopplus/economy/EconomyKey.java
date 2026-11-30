package corelinks.henry.hshopplus.economy;

import java.util.Locale;

public record EconomyKey(String provider, String currency) {

    public static final String DEFAULT_CURRENCY = "default";

    public EconomyKey {
        provider = provider.trim().toUpperCase(Locale.ROOT);
        currency = currency == null || currency.isBlank() ? DEFAULT_CURRENCY : currency.trim().toLowerCase(Locale.ROOT);
    }

    public String display() {
        return provider + ":" + currency;
    }
}
