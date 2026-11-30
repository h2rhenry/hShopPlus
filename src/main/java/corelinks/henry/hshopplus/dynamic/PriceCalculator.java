package corelinks.henry.hshopplus.dynamic;

import corelinks.henry.hshopplus.config.DynamicSettings;
import corelinks.henry.hshopplus.util.Numbers;

public final class PriceCalculator {

    private static final double MAX_STOCK_RATIO = 100.0;
    private static final double MAX_EXPONENT = 20.0;

    public record Input(double previousMultiplier, double previousEma, long stock, long target, boolean stockActive,
                        long purchases, long sales) {
    }

    public record Result(double multiplier, double ema, double demandIndicator, double stockMultiplier,
                         double demandMultiplier) {
    }

    public Result calculate(Input input, DynamicSettings.Calculation settings) {
        double previous = Numbers.clamp(Numbers.finite(input.previousMultiplier(), 1.0), settings.minMultiplier(), settings.maxMultiplier());
        double stockMultiplier = 1.0;
        if (input.stockActive() && input.target() > 0) {
            double ratio = input.target() / Math.max((double) input.stock(), settings.epsilon());
            stockMultiplier = Numbers.clamp(ratio, 1.0 / MAX_STOCK_RATIO, MAX_STOCK_RATIO);
        }
        double indicator = Numbers.clamp(
                (input.purchases() - input.sales()) / Math.max(settings.referenceVolume(), 1.0), -10.0, 10.0);
        double alpha = Numbers.clamp(settings.emaAlpha(), 0.0, 1.0);
        double ema = Numbers.finite(alpha * indicator + (1.0 - alpha) * Numbers.finite(input.previousEma(), 0.0), 0.0);
        double exponent = Numbers.clamp(settings.demandSensitivity() * ema, -MAX_EXPONENT, MAX_EXPONENT);
        double demandMultiplier = Math.exp(exponent);
        double raw = Math.pow(stockMultiplier, settings.stockWeight()) * Math.pow(demandMultiplier, settings.demandWeight());
        double target = Numbers.clamp(Numbers.finite(raw, 1.0), settings.minMultiplier(), settings.maxMultiplier());
        double lower = previous * (1.0 - settings.maxPriceChange());
        double upper = previous * (1.0 + settings.maxPriceChange());
        double limited = Numbers.clamp(target, Math.min(lower, upper), Math.max(lower, upper));
        double multiplier = Numbers.clamp(limited, settings.minMultiplier(), settings.maxMultiplier());
        return new Result(multiplier, ema, indicator, stockMultiplier, demandMultiplier);
    }
}
