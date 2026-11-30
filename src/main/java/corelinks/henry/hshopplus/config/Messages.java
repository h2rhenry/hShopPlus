package corelinks.henry.hshopplus.config;

import corelinks.henry.hshopplus.util.Text;
import java.io.File;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

public final class Messages {

    private final Plugin plugin;
    private volatile YamlConfiguration messages = new YamlConfiguration();

    public Messages(Plugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), "messages.yml");
        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        try (Reader reader = new InputStreamReader(plugin.getResource("messages.yml"), StandardCharsets.UTF_8)) {
            loaded.setDefaults(YamlConfiguration.loadConfiguration(reader));
        } catch (Exception exception) {
            plugin.getLogger().warning("Could not read bundled messages.yml defaults: " + exception.getMessage());
        }
        messages = loaded;
    }

    public String raw(String key) {
        String value = messages.getString(key);
        return value == null ? key : value;
    }

    public String raw(String key, Map<String, String> vars) {
        return Text.apply(raw(key), vars);
    }

    public List<String> lines(String key) {
        return messages.getStringList(key);
    }

    public Component component(String key, Map<String, String> vars) {
        return Text.colorize(raw("prefix") + raw(key, vars));
    }

    public void send(CommandSender sender, String key, Map<String, String> vars) {
        String text = raw(key, vars);
        if (!text.isEmpty()) {
            sender.sendMessage(Text.colorize(raw("prefix") + text));
        }
    }

    public void send(CommandSender sender, String key) {
        send(sender, key, Map.of());
    }

    public void sendPlain(CommandSender sender, String key, Map<String, String> vars) {
        sender.sendMessage(Text.colorize(raw(key, vars)));
    }

    public void broadcast(String key, Map<String, String> vars) {
        Bukkit.broadcast(component(key, vars));
    }
}
