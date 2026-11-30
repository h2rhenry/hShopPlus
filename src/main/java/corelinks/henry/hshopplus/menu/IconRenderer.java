package corelinks.henry.hshopplus.menu;

import corelinks.henry.hshopplus.integration.PlaceholderApplier;
import corelinks.henry.hshopplus.item.ItemSpec;
import corelinks.henry.hshopplus.item.VanillaItemProvider;
import corelinks.henry.hshopplus.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class IconRenderer {

    private final VanillaItemProvider vanilla = new VanillaItemProvider();
    private final Supplier<PlaceholderApplier> placeholders;

    public IconRenderer(Supplier<PlaceholderApplier> placeholders) {
        this.placeholders = placeholders;
    }

    public ItemStack render(ItemSpec spec, Player player, Map<String, String> vars) {
        String name = spec.name() == null ? null : process(spec.name(), player, vars);
        List<String> lore = new ArrayList<>(spec.lore().size());
        for (String line : spec.lore()) {
            lore.add(process(line, player, vars));
        }
        return vanilla.create(spec.withText(name, lore), 1).orElseGet(() -> new ItemStack(Material.BARRIER));
    }

    public String process(String text, Player player, Map<String, String> vars) {
        return placeholders.get().apply(player, Text.apply(text, vars));
    }
}
