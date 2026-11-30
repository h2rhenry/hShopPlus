package corelinks.henry.hshopplus.integration;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;

public final class PlaceholderApiHook implements PlaceholderApplier {

    @Override
    public String apply(Player player, String text) {
        return PlaceholderAPI.setPlaceholders(player, text);
    }
}
