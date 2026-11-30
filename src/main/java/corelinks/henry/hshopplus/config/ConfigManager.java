package corelinks.henry.hshopplus.config;

import org.bukkit.plugin.java.JavaPlugin;

public final class ConfigManager {

    private final JavaPlugin plugin;
    private volatile PluginSettings settings;

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload(ConfigIssues issues) {
        plugin.reloadConfig();
        settings = new SettingsParser(issues).parse(plugin.getConfig());
    }

    public PluginSettings settings() {
        return settings;
    }

    public DynamicSettings dynamic() {
        return settings.dynamic();
    }
}
