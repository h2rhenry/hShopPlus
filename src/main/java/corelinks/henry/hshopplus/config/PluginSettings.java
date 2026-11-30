package corelinks.henry.hshopplus.config;

import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.item.ItemSpec;
import java.util.List;
import java.util.Map;

public record PluginSettings(DatabaseSettings database, ShopSettings shop, SellSettings sell, LimitSettings limits,
                             Map<String, SoundSpec> sounds, DynamicSettings dynamic) {

    public record DatabaseSettings(String file, int flushIntervalSeconds, BackupSettings backup) {
    }

    public record BackupSettings(boolean enabled, boolean onStartup, int intervalHours, int maxBackups) {
    }

    public record ShopSettings(String mainMenu, int defaultQuantity, int maxQuantity, long clickCooldownMillis,
                               List<String> buyLore, List<String> sellLore, List<String> stockLore,
                               List<String> trendLore, List<String> quantityLore) {
    }

    public record SellButton(int slot, ItemSpec icon, ItemSpec pendingIcon) {
    }

    public record SellInfo(int slot, ItemSpec icon, String lineFormat, int maxLines, List<String> emptyLore,
                           List<String> footerLore) {
    }

    public record SellSettings(String title, int rows, EconomyKey economy, boolean confirmGui,
                               boolean confirmIndividual, boolean keepOpen, boolean allowDamaged,
                               SellButton confirm, SellButton cancel, SellButton sellAll, SellInfo info,
                               ItemSpec filler) {

        public int size() {
            return rows * 9;
        }

        public int itemAreaSize() {
            return size() - 9;
        }
    }

    public record LimitSettings(int maxQuantityPerTransaction, int maxTransactionsPerMinute, int impactWindowMinutes,
                                int maxImpactPerItem, int abnormalThreshold) {
    }

    public record SoundSpec(String key, float volume, float pitch) {
    }
}
