package corelinks.henry.hshopplus.config;

import java.util.concurrent.TimeUnit;

public record DynamicSettings(boolean enabled, Update update, Calculation calculation, Stock stock,
                              Stabilization stabilization, int historyRetentionDays) {

    public record Update(long interval, TimeUnit unit, boolean updateOnStartup, boolean catchUpAfterRestart,
                         boolean broadcast, int maxCatchUpCycles) {

        public long intervalMillis() {
            return unit.toMillis(interval);
        }
    }

    public record Calculation(double stockWeight, double demandWeight, double emaAlpha, double demandSensitivity,
                              double minMultiplier, double maxMultiplier, double maxPriceChange,
                              double referenceVolume, double epsilon) {
    }

    public record Stock(boolean enabled, long defaultInitial, long defaultTarget, long defaultMin, long defaultMax) {
    }

    public record Stabilization(boolean enabled, double stockRecoveryRate) {
    }
}
