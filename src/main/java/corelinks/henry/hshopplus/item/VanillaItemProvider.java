package corelinks.henry.hshopplus.item;

import corelinks.henry.hshopplus.util.Inventories;
import corelinks.henry.hshopplus.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.potion.PotionType;

public final class VanillaItemProvider implements ItemProvider {

    @Override
    public String id() {
        return ItemSpec.VANILLA;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public boolean cacheable() {
        return true;
    }

    @Override
    public Optional<ItemStack> create(ItemSpec spec, int amount) {
        if (spec.material() == null || spec.material().isAir() || !spec.material().isItem()) {
            return Optional.empty();
        }
        ItemStack stack = new ItemStack(spec.material(), Math.max(1, amount));
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return Optional.empty();
        }
        if (spec.name() != null && !spec.name().isEmpty()) {
            meta.displayName(Text.item(spec.name()));
        }
        if (!spec.lore().isEmpty()) {
            List<Component> lore = new ArrayList<>(spec.lore().size());
            for (String line : spec.lore()) {
                lore.add(Text.item(line));
            }
            meta.lore(lore);
        }
        if (spec.customModelData() >= 0) {
            CustomModelDataComponent component = meta.getCustomModelDataComponent();
            component.setFloats(List.of((float) spec.customModelData()));
            meta.setCustomModelDataComponent(component);
        }
        for (ItemFlag flag : spec.flags()) {
            meta.addItemFlags(flag);
        }
        for (Map.Entry<Enchantment, Integer> entry : spec.enchantments().entrySet()) {
            meta.addEnchant(entry.getKey(), entry.getValue(), true);
        }
        if (spec.glow()) {
            meta.setEnchantmentGlintOverride(true);
        }
        if (spec.potion() != null && meta instanceof PotionMeta potionMeta) {
            NamespacedKey key = NamespacedKey.fromString(spec.potion().toLowerCase());
            PotionType type = key == null ? null : Registry.POTION.get(key);
            if (type != null) {
                potionMeta.setBasePotionType(type);
            }
        }
        stack.setItemMeta(meta);
        return Optional.of(stack);
    }

    @Override
    public Optional<String> identify(ItemStack stack) {
        if (Inventories.isEmpty(stack)) {
            return Optional.empty();
        }
        return Optional.of(signature(stack));
    }

    @Override
    public Optional<String> identityOf(ItemSpec spec) {
        return create(spec, 1).flatMap(this::identify);
    }

    public static String signature(ItemStack stack) {
        StringBuilder builder = new StringBuilder("VANILLA:").append(stack.getType().name());
        if (!stack.hasItemMeta()) {
            return builder.toString();
        }
        ItemMeta meta = stack.getItemMeta();
        List<Float> modelData = meta.getCustomModelDataComponent().getFloats();
        if (!modelData.isEmpty()) {
            builder.append("|cmd=").append(modelData);
        }
        Map<String, Integer> enchants = new TreeMap<>();
        for (Map.Entry<Enchantment, Integer> entry : meta.getEnchants().entrySet()) {
            enchants.put(entry.getKey().getKey().toString(), entry.getValue());
        }
        if (meta instanceof EnchantmentStorageMeta storage) {
            for (Map.Entry<Enchantment, Integer> entry : storage.getStoredEnchants().entrySet()) {
                enchants.put("stored:" + entry.getKey().getKey(), entry.getValue());
            }
        }
        if (!enchants.isEmpty()) {
            builder.append("|ench=").append(enchants);
        }
        if (meta.hasDisplayName()) {
            builder.append("|name=").append(Text.plain(meta.displayName()));
        }
        List<Component> lore = meta.lore();
        if (lore != null && !lore.isEmpty()) {
            builder.append("|lore=");
            for (Component line : lore) {
                builder.append(Text.plain(line)).append('\n');
            }
        }
        if (meta instanceof PotionMeta potionMeta) {
            PotionType base = potionMeta.getBasePotionType();
            if (base != null) {
                builder.append("|potion=").append(base.getKey());
            }
            if (potionMeta.hasCustomEffects()) {
                builder.append("|effects=").append(potionMeta.getCustomEffects().size());
            }
        }
        return builder.toString();
    }
}
