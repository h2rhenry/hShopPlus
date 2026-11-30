package corelinks.henry.hshopplus;

import corelinks.henry.hshopplus.admin.AdminGui;
import corelinks.henry.hshopplus.admin.AdminHolder;
import corelinks.henry.hshopplus.admin.AdminListener;
import corelinks.henry.hshopplus.admin.AdminOperations;
import corelinks.henry.hshopplus.api.HShopPlusApi;
import corelinks.henry.hshopplus.api.HShopPlusApiImpl;
import corelinks.henry.hshopplus.command.AdminCommand;
import corelinks.henry.hshopplus.command.SellCommand;
import corelinks.henry.hshopplus.command.ShopCommand;
import corelinks.henry.hshopplus.config.CatalogLoader;
import corelinks.henry.hshopplus.config.CatalogService;
import corelinks.henry.hshopplus.config.ConfigIssues;
import corelinks.henry.hshopplus.config.ConfigManager;
import corelinks.henry.hshopplus.config.Messages;
import corelinks.henry.hshopplus.dynamic.DynamicEconomyEngine;
import corelinks.henry.hshopplus.dynamic.MarketHistoryService;
import corelinks.henry.hshopplus.dynamic.MarketState;
import corelinks.henry.hshopplus.dynamic.MarketStatePersister;
import corelinks.henry.hshopplus.dynamic.MarketStateStore;
import corelinks.henry.hshopplus.dynamic.PriceCalculator;
import corelinks.henry.hshopplus.dynamic.PriceManager;
import corelinks.henry.hshopplus.dynamic.StockService;
import corelinks.henry.hshopplus.economy.EconomyKey;
import corelinks.henry.hshopplus.economy.EconomyRegistry;
import corelinks.henry.hshopplus.integration.IntegrationManager;
import corelinks.henry.hshopplus.item.ItemRegistry;
import corelinks.henry.hshopplus.item.ItemService;
import corelinks.henry.hshopplus.menu.IconRenderer;
import corelinks.henry.hshopplus.menu.MenuActionExecutor;
import corelinks.henry.hshopplus.menu.MenuHolder;
import corelinks.henry.hshopplus.menu.MenuListener;
import corelinks.henry.hshopplus.menu.MenuManager;
import corelinks.henry.hshopplus.menu.MenuRenderer;
import corelinks.henry.hshopplus.menu.MenuTradeHandler;
import corelinks.henry.hshopplus.sell.SellGuiManager;
import corelinks.henry.hshopplus.sell.SellListener;
import corelinks.henry.hshopplus.sell.SellService;
import corelinks.henry.hshopplus.shop.ShopCatalog;
import corelinks.henry.hshopplus.storage.BackupService;
import corelinks.henry.hshopplus.storage.Database;
import corelinks.henry.hshopplus.storage.MarketStatisticsRepository;
import corelinks.henry.hshopplus.storage.PriceHistoryRepository;
import corelinks.henry.hshopplus.storage.SchedulerStateRepository;
import corelinks.henry.hshopplus.storage.SchemaMigrator;
import corelinks.henry.hshopplus.storage.ShopItemRepository;
import corelinks.henry.hshopplus.storage.StockRepository;
import corelinks.henry.hshopplus.storage.TransactionRepository;
import corelinks.henry.hshopplus.transaction.AuditLog;
import corelinks.henry.hshopplus.transaction.PlayerCleanupListener;
import corelinks.henry.hshopplus.transaction.TransactionJournal;
import corelinks.henry.hshopplus.transaction.TransactionLimiter;
import corelinks.henry.hshopplus.transaction.TransactionLocks;
import corelinks.henry.hshopplus.transaction.TransactionRecord;
import corelinks.henry.hshopplus.transaction.TransactionService;
import corelinks.henry.hshopplus.util.SoundPlayer;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public final class HenryShopPlus extends JavaPlugin {

    private static final List<String> DEFAULT_FILES = List.of("shops/main.yml", "shops/minerals.yml", "shops/farming.yml",
            "shops/blocks.yml", "shops/custom-items.yml", "shops/premium.yml", "shops/special.yml", "menus/tools.yml",
            "prices/minerals.yml", "prices/farming.yml", "prices/blocks.yml", "prices/custom-items.yml",
            "prices/premium.yml", "prices/special.yml");

    private record StartupData(Map<String, MarketState> states, long lastUpdate, List<TransactionRecord> interrupted) {
    }

    private ConfigManager configManager;
    private Messages messages;
    private EconomyRegistry economy;
    private ItemRegistry itemRegistry;
    private ItemService itemService;
    private IntegrationManager integrations;
    private ScheduledExecutorService scheduler;
    private Database database;
    private MarketStateStore states;
    private PriceManager prices;
    private StockService stock;
    private CatalogService catalogService;
    private ShopItemRepository shopItemRepository;
    private TransactionJournal journal;
    private MarketStatePersister persister;
    private DynamicEconomyEngine engine;
    private BackupService backups;
    private SellGuiManager sellGui;
    private MenuManager menuManager;
    private MenuListener menuListener;
    private SellListener sellListener;
    private AdminListener adminListener;
    private AdminGui adminGui;
    private AdminOperations adminOperations;
    private MarketHistoryService historyService;
    private TransactionLimiter limiter;
    private TransactionLocks locks;
    private boolean started;

    @Override
    public void onEnable() {
        saveDefaults();
        ConfigIssues issues = new ConfigIssues();
        configManager = new ConfigManager(this);
        configManager.reload(issues);
        messages = new Messages(this);
        messages.reload();
        issues.log(getLogger());

        economy = new EconomyRegistry();
        itemRegistry = new ItemRegistry();
        itemService = new ItemService(itemRegistry);
        integrations = new IntegrationManager(this, economy, itemRegistry);
        integrations.registerProviders();
        scheduler = Executors.newScheduledThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "hShopPlus-Worker");
            thread.setDaemon(true);
            return thread;
        });
        database = new Database(getDataFolder().toPath().resolve(configManager.settings().database().file()), getLogger());
        wire();

        StockRepository stockRepository = new StockRepository();
        MarketStatisticsRepository statisticsRepository = new MarketStatisticsRepository();
        SchedulerStateRepository stateRepository = new SchedulerStateRepository();
        TransactionRepository transactionRepository = new TransactionRepository();
        SchemaMigrator migrator = new SchemaMigrator(getLogger());
        database.write(connection -> {
            migrator.migrate(connection);
            Map<String, Long> stocks = stockRepository.loadAll(connection);
            Map<String, MarketState> loaded = statisticsRepository.loadAll(connection, stocks);
            stocks.forEach((id, value) -> loaded.computeIfAbsent(id, key -> MarketState.initial(key, value)));
            long lastUpdate = stateRepository.get(connection, SchedulerStateRepository.LAST_UPDATE).map(HenryShopPlus::parseLong).orElse(0L);
            return new StartupData(loaded, lastUpdate, transactionRepository.markInterrupted(connection));
        }).whenComplete((data, failure) -> {
            try {
                getServer().getScheduler().runTask(this, () -> {
                    if (failure != null) {
                        getLogger().log(Level.SEVERE, "Database initialisation failed; disabling hShopPlus",
                                failure.getCause() == null ? failure : failure.getCause());
                        getServer().getPluginManager().disablePlugin(this);
                    } else {
                        completeStartup(data);
                    }
                });
            } catch (IllegalPluginAccessException exception) {
                getLogger().log(Level.FINE, "Plugin disabled before startup finished", exception);
            }
        });
    }

    private void wire() {
        states = new MarketStateStore();
        prices = new PriceManager(states, configManager::dynamic, economy);
        stock = new StockService(states, configManager::dynamic);
        catalogService = new CatalogService(new CatalogLoader(this, itemRegistry, economy, configManager::dynamic));
        shopItemRepository = new ShopItemRepository();
        TransactionRepository transactionRepository = new TransactionRepository();
        PriceHistoryRepository historyRepository = new PriceHistoryRepository();
        journal = new TransactionJournal(database, transactionRepository);
        AuditLog audit = new AuditLog(getDataFolder().toPath().resolve("logs").resolve("security.log"), scheduler, getLogger());
        locks = new TransactionLocks();
        limiter = new TransactionLimiter(() -> configManager.settings().limits());
        historyService = new MarketHistoryService(database, historyRepository, transactionRepository);
        persister = new MarketStatePersister(states, database, new StockRepository(), new MarketStatisticsRepository(),
                scheduler, getLogger());
        engine = new DynamicEconomyEngine(catalogService, states, configManager::dynamic, new PriceCalculator(), prices,
                stock, database, historyRepository, new SchedulerStateRepository(), scheduler,
                () -> getServer().getScheduler().runTask(this, () -> messages.broadcast("economy.updated", Map.of())), getLogger());
        backups = new BackupService(database, getDataFolder().toPath().resolve("data").resolve("backups"),
                () -> configManager.settings().database().backup(), scheduler, getLogger());

        TransactionService transactions = new TransactionService(() -> configManager.settings().limits(), economy, prices,
                stock, itemService, locks, limiter, journal, audit, getLogger());
        SellService sellService = new SellService(configManager::settings, itemRegistry, catalogService, prices, stock,
                economy, locks, limiter, journal, audit, getLogger());
        SoundPlayer sounds = new SoundPlayer(() -> configManager.settings().sounds());
        IconRenderer icons = new IconRenderer(integrations::placeholderApplier);
        MenuRenderer renderer = new MenuRenderer(icons, itemService, prices, stock, economy, configManager::settings,
                catalogService, integrations::placeholderApplier);
        menuManager = new MenuManager(catalogService, configManager::settings, renderer, messages, sounds,
                integrations::placeholderApplier);
        sellGui = new SellGuiManager(this, configManager::settings, sellService, economy, messages, sounds, icons);
        MenuTradeHandler tradeHandler = new MenuTradeHandler(transactions, sellService, messages, sounds, menuManager);
        MenuActionExecutor executor = new MenuActionExecutor(this, menuManager, tradeHandler, sellGui, catalogService,
                configManager::settings, messages, sounds, integrations::placeholderApplier);
        menuListener = new MenuListener(menuManager, tradeHandler, executor, configManager::settings, messages, sounds);
        sellListener = new SellListener(sellGui, configManager::settings);
        adminOperations = new AdminOperations(states, stock, journal, audit);
        adminGui = new AdminGui(this, catalogService, prices, itemService, historyService, engine, economy,
                configManager::dynamic, messages);
        adminListener = new AdminListener(this, adminGui, adminOperations, catalogService, engine, backups,
                this::toggleDynamic, messages);
    }

    private void completeStartup(StartupData data) {
        ConfigIssues issues = new ConfigIssues();
        states.load(data.states().values());
        catalogService.reloadAll(issues);
        syncCatalog();
        validateEconomies(issues);
        issues.log(getLogger());
        for (TransactionRecord record : data.interrupted()) {
            getLogger().warning("Transaction " + record.id() + " was interrupted by a shutdown (" + record.type() + " "
                    + record.quantity() + "x " + record.itemId() + ", total " + record.totalPrice() + ", actor "
                    + record.actorId() + "); review the player's inventory and balance if they report a problem");
        }
        persister.start(configManager.settings().database().flushIntervalSeconds());
        engine.initialize(data.lastUpdate());
        backups.start();

        getServer().getPluginManager().registerEvents(menuListener, this);
        getServer().getPluginManager().registerEvents(sellListener, this);
        getServer().getPluginManager().registerEvents(adminListener, this);
        getServer().getPluginManager().registerEvents(new PlayerCleanupListener(limiter, locks), this);
        registerCommands();
        integrations.registerPlaceholders(catalogService, prices, configManager::dynamic, engine);
        getServer().getServicesManager().register(HShopPlusApi.class,
                new HShopPlusApiImpl(catalogService, prices, stock, historyService, economy, itemRegistry), this,
                ServicePriority.Normal);
        started = true;
        getLogger().info("hShopPlus enabled with " + catalogService.get().items().size() + " items in "
                + catalogService.get().menus().size() + " menus");
    }

    private void registerCommands() {
        PluginCommand shop = getCommand("shop");
        if (shop != null) {
            ShopCommand command = new ShopCommand(menuManager, catalogService, configManager::settings, messages);
            shop.setExecutor(command);
            shop.setTabCompleter(command);
        }
        PluginCommand sell = getCommand("sell");
        if (sell != null) {
            sell.setExecutor(new SellCommand(sellGui, messages));
        }
        PluginCommand admin = getCommand("hshopplus");
        if (admin != null) {
            AdminCommand command = new AdminCommand(this, this::reload, catalogService, prices, stock, adminOperations,
                    engine, historyService, economy, configManager::dynamic, adminGui, messages);
            admin.setExecutor(command);
            admin.setTabCompleter(command);
        }
    }

    private int reload(String shopId) {
        ConfigIssues issues = new ConfigIssues();
        closeGuis();
        configManager.reload(issues);
        messages.reload();
        itemService.clearCache();
        boolean found = true;
        if (shopId == null) {
            catalogService.reloadAll(issues);
        } else {
            found = catalogService.reloadShop(shopId, issues);
        }
        syncCatalog();
        validateEconomies(issues);
        persister.start(configManager.settings().database().flushIntervalSeconds());
        issues.log(getLogger());
        return found ? issues.size() : -1;
    }

    private void syncCatalog() {
        ShopCatalog catalog = catalogService.get();
        stock.ensureStates(catalog.items());
        database.writeLogged("sync shop items", connection -> {
            shopItemRepository.upsertAll(connection, catalog.items());
            return null;
        });
    }

    private void validateEconomies(ConfigIssues issues) {
        EconomyKey sellKey = configManager.settings().sell().economy();
        economy.problem(sellKey).ifPresent(problem -> issues.warn("config.yml sell-gui.economy", problem));
    }

    private void toggleDynamic() {
        getConfig().set("dynamic-economy.enabled", !configManager.dynamic().enabled());
        saveConfig();
        configManager.reload(new ConfigIssues());
    }

    private void closeGuis() {
        sellGui.closeAll();
        for (Player player : Bukkit.getOnlinePlayers()) {
            InventoryHolder holder = player.getOpenInventory().getTopInventory().getHolder(false);
            if (holder instanceof MenuHolder || holder instanceof AdminHolder) {
                player.closeInventory();
            }
        }
    }

    private void saveDefaults() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "messages.yml").exists()) {
            saveResource("messages.yml", false);
        }
        if (!new File(getDataFolder(), "shops").exists()) {
            for (String path : DEFAULT_FILES) {
                saveResource(path, false);
            }
        }
    }

    @Override
    public void onDisable() {
        if (sellGui != null) {
            closeGuis();
        }
        HandlerList.unregisterAll(this);
        if (integrations != null) {
            integrations.shutdown();
        }
        getServer().getServicesManager().unregisterAll(this);
        if (engine != null) {
            engine.stop();
        }
        if (backups != null) {
            backups.stop();
        }
        if (persister != null) {
            persister.stop();
            if (started) {
                try {
                    persister.flush().get(20, TimeUnit.SECONDS);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException | TimeoutException exception) {
                    getLogger().log(Level.SEVERE, "Final market state flush failed", exception);
                }
            }
        }
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                scheduler.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
        if (database != null) {
            database.close();
        }
    }

    private static long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            return 0L;
        }
    }
}
