package corelinks.henry.hshopplus.shop;

import corelinks.henry.hshopplus.item.ItemSpec;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.bukkit.Material;

public final class ShopCatalog {

    public static final ShopCatalog EMPTY = new ShopCatalog(Map.of(), Map.of());

    private final Map<String, ShopItem> items;
    private final Map<String, ShopMenuDefinition> menus;
    private final Map<String, ShopItem> byIdentity = new HashMap<>();
    private final Map<Material, ShopItem> byMaterial = new HashMap<>();

    public ShopCatalog(Map<String, ShopItem> items, Map<String, ShopMenuDefinition> menus) {
        this.items = Collections.unmodifiableMap(new LinkedHashMap<>(items));
        this.menus = Collections.unmodifiableMap(new LinkedHashMap<>(menus));
        for (ShopItem item : items.values()) {
            if (item.identity() != null) {
                byIdentity.putIfAbsent(item.identity(), item);
            }
            if (ItemSpec.VANILLA.equals(item.spec().provider()) && item.spec().material() != null) {
                byMaterial.putIfAbsent(item.spec().material(), item);
            }
        }
    }

    public Optional<ShopItem> item(String id) {
        return Optional.ofNullable(items.get(id.toLowerCase(Locale.ROOT)));
    }

    public Optional<ShopItem> find(String key) {
        Optional<ShopItem> direct = item(key);
        if (direct.isPresent()) {
            return direct;
        }
        Material material = Material.matchMaterial(key);
        return material == null ? Optional.empty() : Optional.ofNullable(byMaterial.get(material));
    }

    public Optional<ShopItem> byIdentity(String identity) {
        return Optional.ofNullable(byIdentity.get(identity));
    }

    public Optional<ShopMenuDefinition> menu(String id) {
        return Optional.ofNullable(menus.get(id.toLowerCase(Locale.ROOT)));
    }

    public Collection<ShopItem> items() {
        return items.values();
    }

    public Collection<ShopMenuDefinition> menus() {
        return menus.values();
    }
}
