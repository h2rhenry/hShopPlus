package corelinks.henry.hshopplus.transaction;

import corelinks.henry.hshopplus.util.Text;
import java.util.Locale;
import java.util.Map;

public record TradeResult(Outcome outcome, String messageKey, Map<String, String> vars) {

    public enum Outcome {
        SUCCESS, NO_PERMISSION, INVALID_QUANTITY, NOT_BUYABLE, NOT_SELLABLE, PROVIDER_UNAVAILABLE, ITEM_UNAVAILABLE,
        INSUFFICIENT_FUNDS, INSUFFICIENT_STOCK, NO_SPACE, LIMIT_EXCEEDED, RATE_LIMITED, BUSY, PRICE_CHANGED,
        ECONOMY_FAILED, INTERNAL_ERROR, NOTHING_TO_SELL
    }

    public static TradeResult success(String messageKey, String... vars) {
        return new TradeResult(Outcome.SUCCESS, messageKey, Text.vars(vars));
    }

    public static TradeResult failure(Outcome outcome, String... vars) {
        return new TradeResult(outcome, "trade." + outcome.name().toLowerCase(Locale.ROOT).replace('_', '-'), Text.vars(vars));
    }

    public boolean isSuccess() {
        return outcome == Outcome.SUCCESS;
    }
}
