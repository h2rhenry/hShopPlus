package corelinks.henry.hshopplus.config;

import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.item.ItemRegistry;
import corelinks.henry.hshopplus.item.ItemSpec;
import corelinks.henry.hshopplus.shop.ButtonDefinition;
import corelinks.henry.hshopplus.shop.MenuAction;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.shop.ShopMenuDefinition;
import corelinks.henry.hshopplus.shop.StockSettings;
import corelinks.henry.hshopplus.util.Text;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public final class CatalogLoader {

    private final Plugin plugin;
    private final ItemRegistry itemRegistry;
    private final EconomyRegistry economyRegistry;
    private final Supplier<DynamicSettings> dynamicSettings;

    public CatalogLoader(Plugin plugin, ItemRegistry itemRegistry, EconomyRegistry economyRegistry,
                         Supplier<DynamicSettings> dynamicSettings) {
        this.plugin = plugin;
        this.itemRegistry = itemRegistry;
        this.economyRegistry = economyRegistry;
        this.dynamicSettings = dynamicSettings;
    }

    public ShopCatalog load(ConfigIssues issues) {
        ItemSpecParser specParser = new ItemSpecParser(issues);
        SettingsParser settingsParser = new SettingsParser(issues);
        Map<String, ShopMenuDefinition> menus = new LinkedHashMap<>();
        for (String folder : List.of("shops", "menus")) {
            for (File file : yamlFiles(folder)) {
                parseMenu(file, folder, menus, specParser, settingsParser, issues);
            }
        }
        Map<String, ShopItem> items = new LinkedHashMap<>();
        for (File file : yamlFiles("prices")) {
            parsePrices(file, menus, items, specParser, issues);
        }
        validateMenus(menus, items, issues);
        return new ShopCatalog(items, menus);
    }

    private List<File> yamlFiles(String folder) {
        File directory = new File(plugin.getDataFolder(), folder);
        File[] files = directory.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) {
            return List.of();
        }
        List<File> sorted = new ArrayList<>(Arrays.asList(files));
        sorted.sort(Comparator.comparing(File::getName));
        return sorted;
    }

    private void parseMenu(File file, String folder, Map<String, ShopMenuDefinition> menus, ItemSpecParser specParser,
                           SettingsParser settingsParser, ConfigIssues issues) {
        String context = folder + "/" + file.getName();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection shop = yaml.getConfigurationSection("shop");
        if (shop == null) {
            issues.warn(context, "missing 'shop' section");
            return;
        }
        if (!shop.getBoolean("enabled", true)) {
            return;
        }
        String fileName = file.getName().substring(0, file.getName().length() - 4);
        String id = shop.getString("id", fileName).toLowerCase(Locale.ROOT);
        if (menus.containsKey(id)) {
            issues.warn(context, "duplicate menu id '" + id + "' ignored");
            return;
        }
        int size = shop.getInt("size", 54);
        if (size < 9 || size > 54 || size % 9 != 0) {
            issues.warn(context, "size must be a multiple of 9 between 9 and 54; using 54");
            size = 54;
        }
        EconomyKey economy = null;
        if (shop.isConfigurationSection("economy")) {
            economy = settingsParser.economyKey(shop, "economy");
            economyRegistry.problem(economy).ifPresent(problem -> issues.warn(context, problem));
        }
        List<Integer> contentSlots = new ArrayList<>();
        List<String> itemIds = new ArrayList<>();
        ConfigurationSection content = shop.getConfigurationSection("content");
        if (content != null) {
            contentSlots.addAll(parseSlots(content, "slots", size, context, issues));
            for (String itemId : content.getStringList("items")) {
                itemIds.add(itemId.toLowerCase(Locale.ROOT));
            }
        }
        List<ButtonDefinition> buttons = new ArrayList<>();
        ConfigurationSection buttonSection = shop.getConfigurationSection("buttons");
        if (buttonSection != null) {
            for (String buttonId : buttonSection.getKeys(false)) {
                ConfigurationSection section = buttonSection.getConfigurationSection(buttonId);
                if (section != null) {
                    parseButton(buttonId, section, size, context, specParser, issues).ifPresent(buttons::add);
                }
            }
        }
        ItemSpec fill = null;
        if (shop.isConfigurationSection("fill")) {
            fill = specParser.parseIcon(shop.getConfigurationSection("fill"), context + " fill").orElse(null);
        }
        menus.put(id, new ShopMenuDefinition(id, shop.getString("title", id), size, blankToNull(shop.getString("parent")),
                blankToNull(shop.getString("permission")), economy, contentSlots, itemIds, buttons, fill));
    }

    private Optional<ButtonDefinition> parseButton(String id, ConfigurationSection section, int size, String context,
                                                   ItemSpecParser specParser, ConfigIssues issues) {
        String buttonContext = context + " buttons." + id;
        Optional<ItemSpec> icon = specParser.parseIcon(section, buttonContext);
        if (icon.isEmpty()) {
            return Optional.empty();
        }
        List<Integer> slots = new ArrayList<>(parseSlots(section, "slots", size, buttonContext, issues));
        if (section.contains("slot")) {
            int slot = section.getInt("slot", -1);
            if (slot >= 0 && slot < size) {
                slots.add(slot);
            } else {
                issues.warn(buttonContext, "slot " + slot + " is outside the menu");
            }
        }
        if (slots.isEmpty()) {
            issues.warn(buttonContext, "button has no valid slot");
            return Optional.empty();
        }
        ButtonDefinition.Role role = switch (section.getString("role", id).toLowerCase(Locale.ROOT)) {
            case "previous" -> ButtonDefinition.Role.PREVIOUS;
            case "next" -> ButtonDefinition.Role.NEXT;
            default -> ButtonDefinition.Role.NORMAL;
        };
        return Optional.of(new ButtonDefinition(id, slots, icon.get(), blankToNull(section.getString("permission")),
                section.getString("deny-message", ""), role,
                actions(section.getStringList("actions"), buttonContext, issues),
                actions(section.getStringList("left-actions"), buttonContext, issues),
                actions(section.getStringList("right-actions"), buttonContext, issues)));
    }

    private List<MenuAction> actions(List<String> lines, String context, ConfigIssues issues) {
        List<MenuAction> actions = new ArrayList<>();
        for (String line : lines) {
            Optional<MenuAction> action = MenuAction.parse(line);
            if (action.isPresent()) {
                actions.add(action.get());
            } else {
                issues.warn(context, "invalid action '" + line + "'");
            }
        }
        return actions;
    }

    private List<Integer> parseSlots(ConfigurationSection section, String key, int size, String context,
                                     ConfigIssues issues) {
        List<Integer> slots = new ArrayList<>();
        List<?> raw = section.getList(key);
        if (raw == null) {
            return slots;
        }
        for (Object entry : raw) {
            String text = String.valueOf(entry).trim();
            try {
                int dash = text.indexOf('-', 1);
                int from = Integer.parseInt(dash > 0 ? text.substring(0, dash).trim() : text);
                int to = dash > 0 ? Integer.parseInt(text.substring(dash + 1).trim()) : from;
                for (int slot = Math.min(from, to); slot <= Math.max(from, to); slot++) {
                    if (slot < 0 || slot >= size) {
                        issues.warn(context, "slot " + slot + " is outside the menu");
                    } else {
                        slots.add(slot);
                    }
                }
            } catch (NumberFormatException exception) {
                issues.warn(context, "invalid slot '" + text + "'");
            }
        }
        return slots;
    }

    private void parsePrices(File file, Map<String, ShopMenuDefinition> menus, Map<String, ShopItem> items,
                             ItemSpecParser specParser, ConfigIssues issues) {
        String context = "prices/" + file.getName();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String shopId = yaml.getString("shop", "").toLowerCase(Locale.ROOT);
        ShopMenuDefinition shop = menus.get(shopId);
        if (shop == null || shop.economy() == null) {
            if (!shopId.isEmpty() && !yaml.getBoolean("optional", false)) {
                issues.warn(context, "shop '" + shopId + "' does not exist, is disabled, or has no economy section");
            }
            return;
        }
        ConfigurationSection section = yaml.getConfigurationSection("items");
        if (section == null) {
            return;
        }
        for (String rawId : section.getKeys(false)) {
            ConfigurationSection itemSection = section.getConfigurationSection(rawId);
            if (itemSection == null || !itemSection.getBoolean("enabled", true)) {
                continue;
            }
            String id = rawId.toLowerCase(Locale.ROOT);
            String itemContext = context + " items." + rawId;
            if (items.containsKey(id)) {
                issues.warn(itemContext, "duplicate item id ignored");
                continue;
            }
            parseItem(id, shop, itemSection, specParser, itemContext, issues).ifPresent(item -> items.put(id, item));
        }
    }

    private Optional<ShopItem> parseItem(String id, ShopMenuDefinition shop, ConfigurationSection section,
                                         ItemSpecParser specParser, String context, ConfigIssues issues) {
        ConfigurationSection specSection = section.isConfigurationSection("item") ? section.getConfigurationSection("item") : section;
        if (!specSection.contains("material") && !specSection.contains("type")) {
            issues.warn(context, "item definition needs a 'type' or 'material'");
            return Optional.empty();
        }
        Optional<ItemSpec> parsed = specParser.parse(specSection, context + ".item");
        if (parsed.isEmpty()) {
            return Optional.empty();
        }
        ItemSpec spec = parsed.get();
        if (itemRegistry.provider(spec.provider()).isEmpty()) {
            issues.warn(context, "item provider " + spec.provider() + " is not available; item skipped");
            return Optional.empty();
        }
        Optional<String> identity = itemRegistry.identityOf(spec);
        if (identity.isEmpty()) {
            issues.warn(context, "item could not be generated or identified; item skipped");
            return Optional.empty();
        }
        double buy = price(section, "buy", context, issues);
        double sell = price(section, "sell", context, issues);
        if (buy <= 0.0 && sell <= 0.0) {
            issues.warn(context, "item has neither a buy nor a sell price; item skipped");
            return Optional.empty();
        }
        if (buy > 0.0 && sell > buy) {
            issues.warn(context, "sell price is higher than buy price; sell price will be capped at the buy price");
        }
        double minBuy = optionalPrice(section, "min-buy", context, issues);
        double maxBuy = optionalPrice(section, "max-buy", context, issues);
        double minSell = optionalPrice(section, "min-sell", context, issues);
        double maxSell = optionalPrice(section, "max-sell", context, issues);
        if (!Double.isNaN(minBuy) && !Double.isNaN(maxBuy) && minBuy > maxBuy
                || !Double.isNaN(minSell) && !Double.isNaN(maxSell) && minSell > maxSell) {
            issues.warn(context, "minimum price exceeds maximum price; item skipped");
            return Optional.empty();
        }
        return Optional.of(new ShopItem(id, shop.id(), displayName(id, spec), shop.economy(), spec, identity.get(),
                buy, sell, minBuy, maxBuy, minSell, maxSell, section.getBoolean("dynamic", true),
                stock(section.getConfigurationSection("stock"), context, issues)));
    }

    private StockSettings stock(ConfigurationSection section, String context, ConfigIssues issues) {
        DynamicSettings.Stock defaults = dynamicSettings.get().stock();
        if (section == null) {
            return new StockSettings(true, defaults.defaultInitial(), defaults.defaultTarget(), defaults.defaultMin(),
                    defaults.defaultMax(), false);
        }
        long min = Math.max(0L, section.getLong("min", defaults.defaultMin()));
        long max = section.getLong("max", defaults.defaultMax());
        long target = section.getLong("target", defaults.defaultTarget());
        long initial = section.getLong("initial", defaults.defaultInitial());
        if (max <= min || target <= 0 || target > max) {
            issues.warn(context + ".stock", "invalid min/target/max combination; using defaults");
            min = defaults.defaultMin();
            max = defaults.defaultMax();
            target = defaults.defaultTarget();
        }
        initial = Math.max(min, Math.min(max, initial));
        return new StockSettings(section.getBoolean("enabled", true), initial, target, min, max,
                section.getBoolean("limit-purchases", false));
    }

    private double price(ConfigurationSection section, String key, String context, ConfigIssues issues) {
        double value = section.getDouble(key, 0.0);
        if (!Double.isFinite(value) || value < 0.0) {
            issues.warn(context, key + " must be a non-negative number; treated as 0");
            return 0.0;
        }
        return value;
    }

    private double optionalPrice(ConfigurationSection section, String key, String context, ConfigIssues issues) {
        if (!section.contains(key)) {
            return Double.NaN;
        }
        double value = section.getDouble(key, Double.NaN);
        if (!Double.isFinite(value) || value < 0.0) {
            issues.warn(context, key + " must be a non-negative number; ignored");
            return Double.NaN;
        }
        return value;
    }

    private String displayName(String id, ItemSpec spec) {
        if (spec.name() != null && !spec.name().isBlank()) {
            return Text.strip(spec.name());
        }
        Optional<ItemStack> created = itemRegistry.create(spec, 1);
        if (created.isPresent()) {
            ItemStack stack = created.get();
            if (stack.hasItemMeta() && stack.getItemMeta().hasDisplayName()) {
                return Text.plain(stack.getItemMeta().displayName());
            }
            return pretty(stack.getType().name());
        }
        return pretty(id);
    }

    private static String pretty(String raw) {
        StringBuilder builder = new StringBuilder();
        for (String word : raw.toLowerCase(Locale.ROOT).split("[_\\s]+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!builder.isEmpty()) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return builder.toString();
    }

    private void validateMenus(Map<String, ShopMenuDefinition> menus, Map<String, ShopItem> items, ConfigIssues issues) {
        Set<String> reported = new HashSet<>();
        for (ShopMenuDefinition menu : menus.values()) {
            for (String itemId : menu.itemIds()) {
                ShopItem item = items.get(itemId);
                if (item == null) {
                    if (reported.add(menu.id() + ":" + itemId)) {
                        issues.warn("menu " + menu.id(), "content item '" + itemId + "' is not defined");
                    }
                } else if (menu.economy() != null && !item.economy().equals(menu.economy())) {
                    issues.warn("menu " + menu.id(), "item '" + itemId + "' is priced in "
                            + item.economy().display() + " but this menu uses " + menu.economy().display());
                }
            }
            if (menu.parent() != null && !menus.containsKey(menu.parent().toLowerCase(Locale.ROOT))) {
                issues.warn("menu " + menu.id(), "parent menu '" + menu.parent() + "' does not exist");
            }
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
