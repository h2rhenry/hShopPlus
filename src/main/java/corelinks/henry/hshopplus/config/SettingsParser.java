package corelinks.henry.hshopplus.config;

import corelinks.henry.hshopplus.config.PluginSettings.BackupSettings;
import corelinks.henry.hshopplus.config.PluginSettings.DatabaseSettings;
import corelinks.henry.hshopplus.config.PluginSettings.LimitSettings;
import corelinks.henry.hshopplus.config.PluginSettings.SellButton;
import corelinks.henry.hshopplus.config.PluginSettings.SellInfo;
import corelinks.henry.hshopplus.config.PluginSettings.SellSettings;
import corelinks.henry.hshopplus.config.PluginSettings.ShopSettings;
import corelinks.henry.hshopplus.config.PluginSettings.SoundSpec;
import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.item.ItemSpec;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

public final class SettingsParser {

    private final ConfigIssues issues;
    private final ItemSpecParser icons;

    public SettingsParser(ConfigIssues issues) {
        this.issues = issues;
        this.icons = new ItemSpecParser(issues);
    }

    public PluginSettings parse(FileConfiguration config) {
        return new PluginSettings(database(config), shop(config), sell(config), limits(config), sounds(config),
                dynamic(config));
    }

    private DatabaseSettings database(FileConfiguration config) {
        int flush = bounded(config, "database.flush-interval-seconds", 5, 1, 300);
        BackupSettings backup = new BackupSettings(
                config.getBoolean("database.backup.enabled", true),
                config.getBoolean("database.backup.on-startup", true),
                bounded(config, "database.backup.interval-hours", 12, 1, 720),
                bounded(config, "database.backup.max-backups", 10, 1, 1000));
        return new DatabaseSettings(config.getString("database.file", "data/economy.db"), flush, backup);
    }

    private ShopSettings shop(FileConfiguration config) {
        int max = bounded(config, "shop.max-quantity", 2304, 1, 100000);
        int def = bounded(config, "shop.default-quantity", 1, 1, max);
        return new ShopSettings(
                config.getString("shop.main-menu", "main").toLowerCase(Locale.ROOT),
                def,
                max,
                bounded(config, "shop.click-cooldown-ms", 200, 0, 5000),
                config.getStringList("shop.item-lore.buy"),
                config.getStringList("shop.item-lore.sell"),
                config.getStringList("shop.item-lore.stock"),
                config.getStringList("shop.item-lore.trend"),
                config.getStringList("shop.item-lore.quantity"));
    }

    private SellSettings sell(FileConfiguration config) {
        String base = "sell-gui";
        int rows = bounded(config, base + ".rows", 6, 2, 6);
        EconomyKey key = economyKey(config, base + ".economy");
        ItemSpec filler = icon(config, base + ".filler", Material.GRAY_STAINED_GLASS_PANE, " ");
        SellButton confirm = button(config, base + ".buttons.confirm", rows * 9 - 1, Material.LIME_STAINED_GLASS_PANE, "&aSell items");
        SellButton cancel = button(config, base + ".buttons.cancel", rows * 9 - 9, Material.RED_STAINED_GLASS_PANE, "&cCancel");
        SellButton sellAll = button(config, base + ".buttons.sell-all", rows * 9 - 7, Material.HOPPER, "&6Sell inventory");
        ConfigurationSection infoSection = config.getConfigurationSection(base + ".info");
        int infoSlot = infoSection == null ? rows * 9 - 5 : infoSection.getInt("slot", rows * 9 - 5);
        ItemSpec infoIcon = icon(config, base + ".info", Material.PAPER, "&eSale summary");
        SellInfo info = new SellInfo(slotInControlRow(infoSlot, rows, base + ".info.slot", rows * 9 - 5), infoIcon,
                config.getString(base + ".info.line-format", "&f{amount}x {item} &7@ &a{unit} &8= &a{total}"),
                bounded(config, base + ".info.max-lines", 8, 1, 20),
                config.getStringList(base + ".info.empty"),
                config.getStringList(base + ".info.footer"));
        return new SellSettings(
                config.getString(base + ".title", "&8Sell Items"),
                rows, key,
                config.getBoolean(base + ".confirmation.gui", true),
                config.getBoolean(base + ".confirmation.individual", false),
                config.getBoolean(base + ".keep-open-after-sell", true),
                config.getBoolean(base + ".allow-damaged", false),
                confirm, cancel, sellAll, info, filler);
    }

    private LimitSettings limits(FileConfiguration config) {
        return new LimitSettings(
                bounded(config, "limits.max-quantity-per-transaction", 2304, 1, 1000000),
                bounded(config, "limits.max-transactions-per-minute", 30, 1, 10000),
                bounded(config, "limits.market-impact.window-minutes", 60, 1, 10080),
                bounded(config, "limits.market-impact.max-items-per-player-per-item", 512, 0, 10000000),
                bounded(config, "limits.abnormal-volume-threshold", 1500, 1, 100000000));
    }

    private Map<String, SoundSpec> sounds(FileConfiguration config) {
        Map<String, SoundSpec> sounds = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("sounds");
        if (section == null) {
            return sounds;
        }
        for (String name : section.getKeys(false)) {
            String raw = section.getString(name, "").trim();
            if (raw.isEmpty() || raw.equalsIgnoreCase("none")) {
                continue;
            }
            String[] parts = raw.split("\\s+");
            NamespacedKey key = NamespacedKey.fromString(parts[0].toLowerCase(Locale.ROOT));
            if (key == null || Registry.SOUNDS.get(key) == null) {
                issues.warn("config.yml sounds." + name, "unknown sound '" + parts[0] + "'");
                continue;
            }
            sounds.put(name, new SoundSpec(key.toString(), floatPart(parts, 1, 1.0f), floatPart(parts, 2, 1.0f)));
        }
        return sounds;
    }

    private DynamicSettings dynamic(FileConfiguration config) {
        String base = "dynamic-economy";
        TimeUnit unit = TimeUnit.MINUTES;
        String unitName = config.getString(base + ".update.unit", "MINUTES").toUpperCase(Locale.ROOT);
        if (unitName.equals("MINUTES") || unitName.equals("HOURS") || unitName.equals("DAYS")) {
            unit = TimeUnit.valueOf(unitName);
        } else {
            issues.warn("config.yml " + base + ".update.unit", "must be MINUTES, HOURS or DAYS; using MINUTES");
        }
        long interval = Math.max(1L, config.getLong(base + ".update.interval", 180L));
        DynamicSettings.Update update = new DynamicSettings.Update(interval, unit,
                config.getBoolean(base + ".update.update-on-startup", false),
                config.getBoolean(base + ".update.catch-up-after-restart", true),
                config.getBoolean(base + ".update.broadcast", false),
                bounded(config, base + ".update.max-catch-up-cycles", 8, 0, 100));
        double minMultiplier = decimal(config, base + ".calculation.min-multiplier", 0.7, 0.01, 1.0);
        double maxMultiplier = decimal(config, base + ".calculation.max-multiplier", 1.5, 1.0, 100.0);
        DynamicSettings.Calculation calculation = new DynamicSettings.Calculation(
                decimal(config, base + ".calculation.stock-weight", 0.6, 0.0, 10.0),
                decimal(config, base + ".calculation.demand-weight", 0.4, 0.0, 10.0),
                decimal(config, base + ".calculation.ema-alpha", 0.3, 0.01, 1.0),
                decimal(config, base + ".calculation.demand-sensitivity", 0.5, 0.0, 20.0),
                minMultiplier, maxMultiplier,
                decimal(config, base + ".calculation.max-price-change", 0.15, 0.001, 1.0),
                decimal(config, base + ".calculation.reference-volume", 256.0, 1.0, 1.0E9),
                1.0);
        long defaultMin = Math.max(0L, config.getLong(base + ".stock.default-min-stock", 0L));
        long defaultMax = Math.max(defaultMin + 1, config.getLong(base + ".stock.default-max-stock", 100000L));
        long defaultTarget = Math.max(1L, Math.min(defaultMax, config.getLong(base + ".stock.default-target-stock", 1000L)));
        long defaultInitial = Math.max(defaultMin, Math.min(defaultMax, config.getLong(base + ".stock.default-initial-stock", 1000L)));
        DynamicSettings.Stock stock = new DynamicSettings.Stock(config.getBoolean(base + ".stock.enabled", true),
                defaultInitial, defaultTarget, defaultMin, defaultMax);
        DynamicSettings.Stabilization stabilization = new DynamicSettings.Stabilization(
                config.getBoolean(base + ".stabilization.enabled", true),
                decimal(config, base + ".stabilization.stock-recovery-rate", 0.05, 0.0, 1.0));
        return new DynamicSettings(config.getBoolean(base + ".enabled", true), update, calculation, stock,
                stabilization, bounded(config, base + ".history.retention-days", 90, 1, 3650));
    }

    public EconomyKey economyKey(ConfigurationSection root, String path) {
        String provider = root.getString(path + ".provider", "VAULT");
        String currency = root.getString(path + ".currency", EconomyKey.DEFAULT_CURRENCY);
        return new EconomyKey(provider, currency);
    }

    private SellButton button(FileConfiguration config, String path, int defaultSlot, Material material, String name) {
        ConfigurationSection section = config.getConfigurationSection(path);
        int slot = section == null ? defaultSlot : section.getInt("slot", defaultSlot);
        int rows = bounded(config, "sell-gui.rows", 6, 2, 6);
        ItemSpec icon = icon(config, path, material, name);
        ItemSpec pending = null;
        if (section != null && section.isConfigurationSection("pending")) {
            Optional<ItemSpec> parsed = icons.parseIcon(section.getConfigurationSection("pending"), path + ".pending");
            pending = parsed.orElse(null);
        }
        return new SellButton(slotInControlRow(slot, rows, path + ".slot", defaultSlot), icon, pending);
    }

    private ItemSpec icon(FileConfiguration config, String path, Material fallbackMaterial, String fallbackName) {
        ConfigurationSection section = config.getConfigurationSection(path);
        if (section == null || !section.contains("material")) {
            return ItemSpec.vanilla(fallbackMaterial).withText(fallbackName, section == null ? List.of() : section.getStringList("lore"));
        }
        Optional<ItemSpec> parsed = icons.parseIcon(section, "config.yml " + path);
        return parsed.orElseGet(() -> ItemSpec.vanilla(fallbackMaterial).withText(fallbackName, List.of()));
    }

    private int slotInControlRow(int slot, int rows, String path, int fallback) {
        int size = rows * 9;
        if (slot < size - 9 || slot >= size) {
            issues.warn("config.yml " + path, "slot " + slot + " must be inside the last inventory row; using " + fallback);
            return fallback;
        }
        return slot;
    }

    private int bounded(FileConfiguration config, String path, int def, int min, int max) {
        int value = config.getInt(path, def);
        if (value < min || value > max) {
            issues.warn("config.yml " + path, "value " + value + " out of range [" + min + ", " + max + "]; using " + def);
            return def;
        }
        return value;
    }

    private double decimal(FileConfiguration config, String path, double def, double min, double max) {
        double value = config.getDouble(path, def);
        if (!Double.isFinite(value) || value < min || value > max) {
            issues.warn("config.yml " + path, "value " + value + " out of range [" + min + ", " + max + "]; using " + def);
            return def;
        }
        return value;
    }

    private static float floatPart(String[] parts, int index, float fallback) {
        if (parts.length <= index) {
            return fallback;
        }
        try {
            return Float.parseFloat(parts[index]);
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }
}
