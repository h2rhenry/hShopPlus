package corelinks.henry.hshopplus.item;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;

public record ItemSpec(String provider, Material material, String name, List<String> lore, int customModelData,
                       Set<ItemFlag> flags, Map<Enchantment, Integer> enchantments, String potion, boolean glow,
                       Map<String, String> options) {

    public static final String VANILLA = "VANILLA";

    public ItemSpec {
        provider = provider.toUpperCase(Locale.ROOT);
        lore = List.copyOf(lore);
        flags = Set.copyOf(flags);
        enchantments = Map.copyOf(enchantments);
        options = Map.copyOf(options);
    }

    public static ItemSpec vanilla(Material material) {
        return new ItemSpec(VANILLA, material, null, List.of(), -1, Set.of(), Map.of(), null, false, Map.of());
    }

    public ItemSpec withText(String newName, List<String> newLore) {
        return new ItemSpec(provider, material, newName, newLore, customModelData, flags, enchantments, potion, glow, options);
    }

    public ItemSpec withMaterial(Material newMaterial) {
        return new ItemSpec(provider, newMaterial, name, lore, customModelData, flags, enchantments, potion, glow, options);
    }
}
