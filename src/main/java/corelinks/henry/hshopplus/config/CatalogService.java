package corelinks.henry.hshopplus.config;

import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.shop.ShopItem;
import corelinks.henry.hshopplus.shop.ShopMenuDefinition;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

public final class CatalogService implements Supplier<ShopCatalog> {

    private final CatalogLoader loader;
    private volatile ShopCatalog catalog = ShopCatalog.EMPTY;

    public CatalogService(CatalogLoader loader) {
        this.loader = loader;
    }

    @Override
    public ShopCatalog get() {
        return catalog;
    }

    public void reloadAll(ConfigIssues issues) {
        catalog = loader.load(issues);
    }

    public boolean reloadShop(String shopId, ConfigIssues issues) {
        String id = shopId.toLowerCase(Locale.ROOT);
        ShopCatalog fresh = loader.load(issues);
        ShopCatalog old = catalog;
        if (fresh.menu(id).isEmpty() && old.menu(id).isEmpty()) {
            return false;
        }
        Map<String, ShopItem> items = new LinkedHashMap<>();
        for (ShopItem item : old.items()) {
            if (!item.shopId().equals(id)) {
                items.put(item.id(), item);
            }
        }
        for (ShopItem item : fresh.items()) {
            if (item.shopId().equals(id)) {
                items.put(item.id(), item);
            }
        }
        Map<String, ShopMenuDefinition> menus = new LinkedHashMap<>();
        for (ShopMenuDefinition menu : old.menus()) {
            if (!menu.id().equals(id)) {
                menus.put(menu.id(), menu);
            }
        }
        fresh.menu(id).ifPresent(menu -> menus.put(menu.id(), menu));
        catalog = new ShopCatalog(items, menus);
        return true;
    }
}
