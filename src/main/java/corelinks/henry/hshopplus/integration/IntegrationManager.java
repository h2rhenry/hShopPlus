package corelinks.henry.hshopplus.integration;

import corelinks.henry.hshopplus.config.DynamicSettings;
import corelinks.henry.hshopplus.dynamic.DynamicEconomyEngine;
import corelinks.henry.hshopplus.dynamic.PriceManager;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.economy.provider.CoinsEngineEconomyProvider;
import corelinks.henry.hshopplus.economy.provider.PlayerPointsEconomyProvider;
import corelinks.henry.hshopplus.economy.provider.VaultEconomyProvider;
import corelinks.henry.hshopplus.item.ItemRegistry;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import java.util.function.Supplier;
import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

public final class IntegrationManager {

    private final Plugin plugin;
    private final EconomyRegistry economy;
    private final ItemRegistry items;
    private volatile PlaceholderApplier applier = PlaceholderApplier.NONE;
    private ShopPlaceholderExpansion expansion;

    public IntegrationManager(Plugin plugin, EconomyRegistry economy, ItemRegistry items) {
        this.plugin = plugin;
        this.economy = economy;
        this.items = items;
    }

    public void registerProviders() {
        PluginManager manager = plugin.getServer().getPluginManager();
        if (manager.getPlugin("Vault") != null) {
            try {
                economy.register(new VaultEconomyProvider());
                plugin.getLogger().info("Vault economy provider registered");
            } catch (LinkageError error) {
                plugin.getLogger().log(Level.WARNING, "Vault is present but its API could not be used", error);
            }
        }
        if (manager.getPlugin("PlayerPoints") != null) {
            try {
                economy.register(PlayerPointsEconomyProvider.create(plugin.getLogger()));
                plugin.getLogger().info("PlayerPoints economy provider registered");
            } catch (ReflectiveOperationException | LinkageError error) {
                plugin.getLogger().log(Level.WARNING, "PlayerPoints is present but its API does not match the expected signatures; "
                        + "PLAYERPOINTS shops will be unavailable", error);
            }
        }
        if (manager.getPlugin("CoinsEngine") != null) {
            try {
                economy.register(CoinsEngineEconomyProvider.create(plugin.getLogger()));
                plugin.getLogger().info("CoinsEngine economy provider registered");
            } catch (ReflectiveOperationException | LinkageError error) {
                plugin.getLogger().log(Level.WARNING, "CoinsEngine is present but its API does not match the expected signatures; "
                        + "COINSENGINE shops will be unavailable", error);
            }
        }
        if (manager.getPlugin("MMOItems") != null) {
            try {
                items.register(MmoItemsItemProvider.create(plugin.getLogger()));
                plugin.getLogger().info("MMOItems item provider registered");
            } catch (ReflectiveOperationException | LinkageError error) {
                plugin.getLogger().log(Level.WARNING, "MMOItems is present but its API does not match the expected signatures; "
                        + "MMOITEMS items will be unavailable", error);
            }
        }
        if (manager.getPlugin("PlaceholderAPI") != null) {
            try {
                applier = new PlaceholderApiHook();
            } catch (LinkageError error) {
                plugin.getLogger().log(Level.WARNING, "PlaceholderAPI is present but its API could not be used", error);
            }
        }
    }

    public void registerPlaceholders(Supplier<ShopCatalog> catalog, PriceManager prices, Supplier<DynamicSettings> dynamic,
                                     DynamicEconomyEngine engine) {
        if (applier == PlaceholderApplier.NONE) {
            return;
        }
        try {
            expansion = new ShopPlaceholderExpansion(plugin, catalog, prices, dynamic, engine);
            expansion.register();
        } catch (LinkageError error) {
            plugin.getLogger().log(Level.WARNING, "Could not register PlaceholderAPI expansion", error);
        }
    }

    public PlaceholderApplier placeholderApplier() {
        return applier;
    }

    public void shutdown() {
        if (expansion != null) {
            try {
                expansion.unregister();
            } catch (LinkageError error) {
                plugin.getLogger().log(Level.FINE, "PlaceholderAPI expansion already unavailable", error);
            }
            expansion = null;
        }
    }
}
