package corelinks.henry.hshopplus.integration;

import org.bukkit.entity.Player;

@FunctionalInterface
public interface PlaceholderApplier {

    PlaceholderApplier NONE = (player, text) -> text;

    String apply(Player player, String text);
}
