package corelinks.henry.hshopplus.item;

import corelinks.henry.hshopplus.util.Inventories;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.inventory.ItemStack;

public final class ItemRegistry {

    private final VanillaItemProvider vanilla = new VanillaItemProvider();
    private final Map<String, ItemProvider> external = new ConcurrentHashMap<>();

    public void register(ItemProvider provider) {
        external.put(provider.id().toUpperCase(Locale.ROOT), provider);
    }

    public Optional<ItemProvider> provider(String id) {
        String key = id.toUpperCase(Locale.ROOT);
        if (ItemSpec.VANILLA.equals(key)) {
            return Optional.of(vanilla);
        }
        return Optional.ofNullable(external.get(key)).filter(ItemProvider::isAvailable);
    }

    public Optional<ItemStack> create(ItemSpec spec, int amount) {
        return provider(spec.provider()).flatMap(provider -> provider.create(spec, amount));
    }

    public boolean cacheable(ItemSpec spec) {
        return provider(spec.provider()).map(ItemProvider::cacheable).orElse(false);
    }

    public Optional<String> identityOf(ItemSpec spec) {
        return provider(spec.provider()).flatMap(provider -> provider.identityOf(spec));
    }

    public Optional<String> identify(ItemStack stack) {
        if (Inventories.isEmpty(stack)) {
            return Optional.empty();
        }
        for (ItemProvider provider : external.values()) {
            if (provider.isAvailable()) {
                Optional<String> identity = provider.identify(stack);
                if (identity.isPresent()) {
                    return identity;
                }
            }
        }
        return vanilla.identify(stack);
    }
}
