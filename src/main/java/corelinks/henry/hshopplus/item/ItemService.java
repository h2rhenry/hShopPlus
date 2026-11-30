package corelinks.henry.hshopplus.item;

import corelinks.henry.hshopplus.shop.ShopItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.inventory.ItemStack;

public final class ItemService {

    private final ItemRegistry registry;
    private final Map<String, ItemStack> prototypes = new ConcurrentHashMap<>();

    public ItemService(ItemRegistry registry) {
        this.registry = registry;
    }

    public Optional<ItemStack> create(ShopItem item, int amount) {
        ItemStack base;
        if (registry.cacheable(item.spec())) {
            base = prototypes.get(item.id());
            if (base == null) {
                Optional<ItemStack> created = registry.create(item.spec(), 1);
                if (created.isEmpty()) {
                    return Optional.empty();
                }
                base = created.get();
                prototypes.put(item.id(), base);
            }
            base = base.clone();
        } else {
            Optional<ItemStack> created = registry.create(item.spec(), 1);
            if (created.isEmpty()) {
                return Optional.empty();
            }
            base = created.get();
        }
        base.setAmount(Math.max(1, Math.min(amount, base.getMaxStackSize())));
        return Optional.of(base);
    }

    public Optional<ItemStack> icon(ShopItem item) {
        return create(item, 1);
    }

    public List<ItemStack> createStacks(ShopItem item, int quantity) {
        List<ItemStack> stacks = new ArrayList<>();
        int remaining = quantity;
        while (remaining > 0) {
            Optional<ItemStack> stack = create(item, remaining);
            if (stack.isEmpty()) {
                return List.of();
            }
            stacks.add(stack.get());
            remaining -= stack.get().getAmount();
        }
        return stacks;
    }

    public void clearCache() {
        prototypes.clear();
    }
}
