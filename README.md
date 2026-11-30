# hShopPlus

Multi-currency GUI shop, Sell GUI and hybrid dynamic economy for Paper 1.21.4+ (Java 21).

## Build

Requires Java 21 and Gradle 8.10+ (run `gradle wrapper` once if you prefer the wrapper).

```
gradle build
```

The deployable jar is `build/libs/hShopPlus-1.0.0.jar` (SQLite JDBC is packaged inside, unrelocated).

Compile-only dependencies: Paper API, VaultAPI (JitPack), PlaceholderAPI.
PlayerPoints, CoinsEngine and MMOItems are accessed through reflection against their official API classes, so the plugin builds without
their artifacts (PlayerPoints uses its documented `PlayerPoints.getInstance().getAPI()` look/give/take calls). Their method signatures are resolved at startup; on a mismatch the integration is disabled with a clear
console warning and nothing else is affected.

## Installation

1. Put the jar in `plugins/`. Optional: Vault + an economy plugin, PlayerPoints, CoinsEngine, PlaceholderAPI, MMOItems (+ MythicLib).
2. Start the server once. Defaults are written to `plugins/hShopPlus/`.
3. Edit configuration and run `/hshopplus reload`.

```
plugins/hShopPlus/
  config.yml  messages.yml
  shops/    item shops and hub menus (each has an economy section if it sells items)
  menus/    additional navigation menus
  prices/   item definitions (prices, stock, item identity), one file per shop
  data/     economy.db and backups/
  logs/     security.log (abnormal volumes, administrative actions)
```

## Shops, menus and items

`shops/<id>.yml` and `menus/<id>.yml` use the same format. A menu with an `economy` section can contain items:

```yaml
shop:
  id: minerals
  title: "&8Mineral Shop"
  size: 54
  parent: main
  permission: some.permission
  economy:
    provider: VAULT        # VAULT | PLAYERPOINTS | COINSENGINE
    currency: default      # PLAYERPOINTS: points, COINSENGINE: currency id
  content:
    slots: ["10-16", 19]
    items: [coal, diamond]
  buttons:
    back: { slot: 49, material: ARROW, name: "&cBack", actions: ["[BACK]"] }
```

Item definitions live in `prices/*.yml` and belong to one shop (`shop: <id>`), which decides their currency:

```yaml
shop: minerals
items:
  diamond:
    item: { type: VANILLA, material: DIAMOND }
    buy: 240
    sell: 120
    dynamic: true
    min-buy: 180            # optional absolute bounds, default derived from min/max multiplier
    stock: { enabled: true, initial: 1500, target: 2000, min: 0, max: 10000, limit-purchases: false }
```

MMOItems:

```yaml
  legendary_sword:
    item:
      type: MMOITEMS
      mmoitems: { item-type: SWORD, item-id: THAN_KIEM_LAC_LONG }
    buy: 25000
```

Vanilla items support `name`, `lore`, `custom-model-data`, `flags`, `enchantments`, `potion`, `glow`.
Items set `enabled: false` are skipped. Premium and special example shops ship disabled (`enabled: false`).

Button actions: `[OPEN] id`, `[BACK]`, `[CLOSE]`, `[SOUND] key volume pitch`, `[MESSAGE] text`, `[PLAYER] command`,
`[BUY] item [qty]`, `[SELL] item [qty]`, `[QUANTITY] n|+n|-n`, `[SELLGUI]`, `[REFRESH]`.
Buttons support `permission`, `deny-message`, `actions`, `left-actions`, `right-actions`; buttons named or with
`role: previous|next` paginate content.

Clicks on shop items: left = buy selected quantity, shift-left = buy 64, right = sell selected quantity,
shift-right = sell all. The price shown when the menu rendered must still be current or nothing is traded and the menu
refreshes.

## Currencies

Each shop has its own `economy` section. A missing or unavailable provider blocks that shop's transactions; there is never a
fallback to another currency. Providers are validated on startup and reload with console warnings. PlayerPoints only supports
whole numbers, so its prices are rounded to integers. New providers implement `EconomyProvider` and register through
`HShopPlusApi#registerEconomyProvider` (or `EconomyRegistry`) without touching the shop or sell modules.

## Sell GUI

`/sell` opens a GUI where players place items. The bottom row shows a summary (quantities, unit prices, estimated total) and
the Confirm, Sell inventory and Cancel buttons. Press Q on an item to sell only that stack.

- Confirmation is a two-step click (`sell-gui.confirmation`). The second click only executes if the items and every unit price
  still equal the snapshot the player was shown; otherwise nothing is sold, the GUI refreshes and a new confirmation is needed.
- Sell inventory always requires confirmation.
- The Sell GUI pays in `sell-gui.economy` and only recognises items whose shop uses that same currency.
- Items are identified by identity (vanilla: material + model data + enchantments + name + lore + potion; MMOItems: type + id).
  Damaged items (configurable), non-empty shulker boxes and bundles are refused.
- Unsellable items are returned after a sale and on close. Items return on close, quit and shutdown.

## Dynamic economy

Every update cycle (default every 180 minutes; `unit` MINUTES, HOURS or DAYS):

```
stockMultiplier  = clamp(target / max(stock, epsilon), 1/100, 100)
demandIndicator  = clamp((purchases - sales) / referenceVolume, -10, 10)
ema              = alpha * demandIndicator + (1 - alpha) * previousEma
demandMultiplier = exp(clamp(demandSensitivity * ema, -20, 20))
raw              = stockMultiplier^stockWeight * demandMultiplier^demandWeight
target           = clamp(raw, minMultiplier, maxMultiplier)
multiplier       = target limited to previousMultiplier * (1 +/- maxPriceChange)
price            = clamp(base * multiplier, min, max), rounded to the currency's fraction digits
```

The weights are applied once, as exponents, in the combined formula (not additionally inside the stock multiplier).
Stock is a level (persistent), purchases and sales are a flow (reset every cycle), so a single sale is not counted twice in the
same signal. Administrative stock changes only change stock, never the demand counters.
When no transactions happened in a cycle and stabilisation is enabled, stock recovers toward the target by
`stock-recovery-rate` and the EMA decays, so prices return to base and do not drift.
After a restart, missed cycles are replayed (up to `max-catch-up-cycles`) when `catch-up-after-restart` is true.
Sell price never exceeds buy price. Players with `hshopplus.bypass.dynamic` do not move stock or statistics.
Per-player market impact is capped per item and rolling window (`limits.market-impact`; 0 = unlimited): beyond the cap
trades still complete but stop influencing the market.
There are no player-to-player trades, so nothing but shop transactions touches virtual stock.

## Transaction safety

All inventory and economy operations run on the main thread inside one tick; a per-player lock plus a rate limiter guard
re-entry. A journal row (`PENDING`) is queued to the database executor before money or items move and is finalised
`COMMITTED` or `ROLLED_BACK`. If a failure occurs after items were taken but before payment, the items are restored;
if delivery fails before any item was delivered, the withdrawal is refunded. Rows still `PENDING` after a crash are marked
`INTERRUPTED` on the next start and logged with player, item and amount for manual review.
Reloads close all shop, sell and admin GUIs first. Known limitation: items that are inside an open Sell GUI at the moment of
a hard crash (power loss, kill -9) are not recoverable, as with any container GUI.

## Database

SQLite with WAL, a single database executor thread, prepared statements and transactions. Schema versions are in
`SchemaMigrator`. Backups use `VACUUM INTO` into `data/backups/` (interval and retention in `config.yml`).
Startup migration and loading run asynchronously; the plugin finishes enabling on the next tick. Market state is cached in memory
and flushed in batches; transactions are written immediately.

## Commands and permissions

| Command | Permission |
| --- | --- |
| `/shop [menu]` | `hshopplus.use` |
| `/sell` | `hshopplus.sell` |
| `/hshopplus reload [shop]`, `price`, `stock`, `economy ...`, `admin` | `hshopplus.admin` |

`hshopplus.bypass.dynamic` (op) excludes a player's transactions from market influence.

## PlaceholderAPI

`%hshopplus_buy_price_<item>%`, `sell_price`, `base_buy`, `base_sell`, `stock`, `multiplier`, `price_change` (all take an item id
or vanilla material name), `%hshopplus_dynamic_enabled%`, `%hshopplus_next_update%`. Values come from in-memory caches only.

## API

`HShopPlusApi` (Bukkit service): quotes, virtual stock, price and transaction history, provider registration.
`ShopTransactionEvent` is fired after each completed player transaction.
