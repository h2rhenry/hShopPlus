package corelinks.henry.hshopplus.config;

import corelinks.henry.hshopplus.item.ItemSpec;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;

public final class ItemSpecParser {

    private final ConfigIssues issues;

    public ItemSpecParser(ConfigIssues issues) {
        this.issues = issues;
    }

    public Optional<ItemSpec> parse(ConfigurationSection section, String context) {
        String provider = section.getString("type", ItemSpec.VANILLA).toUpperCase(Locale.ROOT);
        Map<String, String> options = new HashMap<>();
        if (!ItemSpec.VANILLA.equals(provider)) {
            ConfigurationSection extension = section.getConfigurationSection(provider.toLowerCase(Locale.ROOT));
            if (extension != null) {
                for (String key : extension.getKeys(false)) {
                    options.put(key.toLowerCase(Locale.ROOT), String.valueOf(extension.get(key)));
                }
            }
        }
        Material material = null;
        String materialName = section.getString("material");
        if (materialName != null) {
            material = Material.matchMaterial(materialName);
            if (material == null) {
                issues.warn(context, "unknown material '" + materialName + "'");
            }
        }
        if (ItemSpec.VANILLA.equals(provider) && (material == null || !material.isItem())) {
            issues.warn(context, "vanilla items require a valid item material");
            return Optional.empty();
        }
        if (!ItemSpec.VANILLA.equals(provider) && material == null) {
            material = Material.STONE;
        }
        Set<ItemFlag> flags = new HashSet<>();
        for (String flagName : section.getStringList("flags")) {
            try {
                flags.add(ItemFlag.valueOf(flagName.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException exception) {
                issues.warn(context, "unknown item flag '" + flagName + "'");
            }
        }
        Map<Enchantment, Integer> enchantments = new HashMap<>();
        ConfigurationSection enchantSection = section.getConfigurationSection("enchantments");
        if (enchantSection != null) {
            for (String name : enchantSection.getKeys(false)) {
                NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
                Enchantment enchantment = key == null ? null : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key);
                int level = enchantSection.getInt(name, 1);
                if (enchantment == null || level < 1) {
                    issues.warn(context, "invalid enchantment '" + name + "'");
                } else {
                    enchantments.put(enchantment, level);
                }
            }
        }
        ItemSpec spec = new ItemSpec(provider, material, section.getString("name"), section.getStringList("lore"),
                section.getInt("custom-model-data", -1), flags, enchantments, section.getString("potion"),
                section.getBoolean("glow", false), options);
        return Optional.of(spec);
    }

    public Optional<ItemSpec> parseIcon(ConfigurationSection section, String context) {
        if (section == null) {
            return Optional.empty();
        }
        Material material = Material.matchMaterial(section.getString("material", ""));
        if (material == null || !material.isItem()) {
            issues.warn(context, "icon requires a valid item material");
            return Optional.empty();
        }
        return parse(section, context).map(spec -> ItemSpec.VANILLA.equals(spec.provider()) ? spec : spec.withMaterial(material));
    }
}
