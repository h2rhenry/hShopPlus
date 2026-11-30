package corelinks.henry.hshopplus.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public final class Numbers {

    private Numbers() {
    }

    public static double finite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    public static double clamp(double value, double min, double max) {
        double safe = finite(value, min);
        return Math.max(min, Math.min(max, safe));
    }

    public static double round(double value, int digits) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return BigDecimal.valueOf(value).setScale(Math.max(0, digits), RoundingMode.HALF_UP).doubleValue();
    }

    public static double smallestUnit(int digits) {
        return Math.pow(10.0, -Math.max(0, digits));
    }

    public static String plain(double value, int digits) {
        return String.format(Locale.US, "%." + Math.max(0, digits) + "f", value);
    }

    public static String grouped(double value, int digits) {
        return String.format(Locale.US, "%,." + Math.max(0, digits) + "f", value);
    }

    public static String percent(double multiplier) {
        return String.format(Locale.US, "%+.1f%%", (multiplier - 1.0) * 100.0);
    }

    public static String duration(long millis) {
        if (millis <= 0) {
            return "now";
        }
        long totalSeconds = millis / 1000;
        long days = totalSeconds / 86400;
        long hours = (totalSeconds % 86400) / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        StringBuilder builder = new StringBuilder();
        if (days > 0) {
            builder.append(days).append("d ");
        }
        if (hours > 0) {
            builder.append(hours).append("h ");
        }
        if (minutes > 0) {
            builder.append(minutes).append("m ");
        }
        if (builder.isEmpty()) {
            builder.append(seconds).append('s');
        }
        return builder.toString().trim();
    }
}
