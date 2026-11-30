package corelinks.henry.hshopplus.item;

import java.util.Optional;
import org.bukkit.inventory.ItemStack;

public interface ItemProvider {

    String id();

    boolean isAvailable();

    boolean cacheable();

    Optional<ItemStack> create(ItemSpec spec, int amount);

    Optional<String> identify(ItemStack stack);

    Optional<String> identityOf(ItemSpec spec);
}
