package corelinks.henry.hshopplus.util;

import corelinks.henry.hshopplus.config.PluginSettings.SoundSpec;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

public final class SoundPlayer {

    private final Supplier<Map<String, SoundSpec>> sounds;

    public SoundPlayer(Supplier<Map<String, SoundSpec>> sounds) {
        this.sounds = sounds;
    }

    public void play(Player player, String event) {
        SoundSpec spec = sounds.get().get(event);
        if (spec != null) {
            player.playSound(player.getLocation(), spec.key(), SoundCategory.MASTER, spec.volume(), spec.pitch());
        }
    }

    public void playRaw(Player player, String raw) {
        String[] parts = raw.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return;
        }
        NamespacedKey key = NamespacedKey.fromString(parts[0].toLowerCase(Locale.ROOT));
        if (key == null || Registry.SOUNDS.get(key) == null) {
            return;
        }
        player.playSound(player.getLocation(), key.toString(), SoundCategory.MASTER, number(parts, 1), number(parts, 2));
    }

    private static float number(String[] parts, int index) {
        if (parts.length <= index) {
            return 1.0f;
        }
        try {
            return Float.parseFloat(parts[index]);
        } catch (NumberFormatException exception) {
            return 1.0f;
        }
    }
}
