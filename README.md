# Sophisticated Tab

A Forge 1.20.1 compatibility addon that adds per-backpack screen-navigation tabs to **Legendary Tabs** or **Mod Tabs** for **Sophisticated Backpacks**, showing each backpack's real `ItemStack` icon and opening that exact bag on click.

## What it does

When **Sophisticated Backpacks** + **Sophisticated Core** and at least one supported tab host (**Legendary Tabs** 2.0+ or **Mod Tabs** 2.7.0+ with MidnightLib) are installed, this addon attaches **one tab per backpack** the player is carrying across inventory, offhand, armor, and equipped accessory slots (such as Curios). Each tab renders the live `ItemStack` icon for that backpack — so dyed, renamed, and upgraded backpacks look distinct — and clicking it opens that specific backpack cleanly via `BackpackOpenCoordinator` and Sophisticated Backpacks' own `BackpackOpenMessage(slot, identifier, handlerName)`. A "return to inventory" tab sits on backpack screens and closes the container properly without recentering the cursor.

### Highlights in 0.8.5

- **Mod-list `Config` button & live in-screen `Open Tab Settings` recovery.** Opening **Mods → Sophisticated Tab → Config** now launches `BackpackSettingsScreen` directly when both keybinds are unbound, and pressing **Open Tab Settings** (`key.sophisticatedtab.openSettings`) now works live while `InventoryScreen`, `BackpackScreen`, `BackpackSettingsScreen`, or other container screens are open (closing Settings back to its return backpack / parent screen on a second press).
- **Ender-linked secondary backpack capacity & pre-close target safety.** `LinkedStorageAccess`, `BackpackDiscovery`, and `StorageLayoutMath.resolveLinkedLayout` propagate authoritative shared-group capacity across carried Ender-linked endpoints without mutating unopened stacks, and `BackpackOpenCoordinator.openBackpack` validates target presence before running `closeQuietly` (as well as re-resolving afterward).
- **Modernized NeoForge 26.1.2 parity (`neoforge-26.1.2/`).** Brings `26.1.2-0.8.5` (Java 25, NeoForge `26.1.2.130`, `Mod Tabs (Forked) 26.1.2-0.2.0`+ with `MidnightLib 1.9.3+26.1-neoforge`) to full `0.8.5` feature parity alongside a staged `neoforge-26.2/` target.

### Highlights in 0.8.4

- **Full Settings strip management.** `BackpackSettingsScreen` now orders carried backpacks in live strip order, adds in-row up/down reorder buttons (`Shift`-click moves straight to first/last) for one-click cross-page reordering, wires the persisted `maxBackpackTabs` cap (`All` or `1`–`36`, raising `MAX_BACKPACK_TAB_POOL` to `36`), and includes an in-screen **Settings Tab: Shown/Hidden** toggle.
- **Container-exit & stale-target safety.** `BackpackOpenCoordinator.openBackpack` now reports open success so escaping `BackpackSettingsScreen` when its return backpack vanished or when opened from a non-inventory container screen (such as Curios) returns cleanly to `InventoryScreen` instead of restoring a closed server menu or trapping the player, and stale `BackpackTabContextMenu` opens dismiss cleanly.
- **Mod Tabs 2.7.0 full layout & pagination parity.** `ModTabsInteractionHandler` preserves Mod Tabs page state via `TabsMenu.markScreenOpenedViaTab`, supports rotated tab bars (`TabsMenu.inverseRotatePoint`/`rotatePoint`) and `TabOrder.RIGHT_TO_LEFT` (`OrderMath.visibleBoundaryForVisualPage`), honors Mod Tabs' 1500 ms edit-mode long-press, and reconciles stale client `containerMenu` after Mod Tabs' `InventoryTab` opens `InventoryScreen`.
- **Live in-screen keybind, theme resilience & persistence hardening.** `Show/Hide Settings Tab` now works live inside `InventoryScreen`, `BackpackScreen`, Settings, and other container screens via `ScreenEvent.KeyPressed.Pre` (ignoring focused `EditBox` / Sophisticated Core `TextBox` inputs and Mod Tabs edit mode). `TabScreenAttacher` pre-checks existing tabs to stop repeat-open log spam, `BackpackTab` uses a single priority bucket (`20`) so third-party tabs never split the backpack group, `BackpackDiscovery` honors saved `inventorySlots` NBT, `BackpackAliasDeduplicator` handles Curios↔Accessories renamed slot aliases (`body`↔`cape`, `head`↔`hat`, `hands`↔`hand`, `bracelet`↔`wrist`, `curio`↔`any`), `GuiThemeLoader` isolates malformed sprites per entry, and `PreferenceSaveScheduler` moves migration backups off the render thread with synchronized shutdown flushing.

### Highlights in 0.8.3

- **Vanilla-style textured Settings GUI & persistent top tabs.** `BackpackSettingsScreen` and `AbstractTabContextMenu` now use a vanilla-beveled `256×256` texture sheet (`assets/sophisticatedtab/textures/gui/settings_screen.png`) and resource-pack-layerable theme schema (`assets/sophisticatedtab/gui/theme.json`), featuring responsive row sizing (`SettingsLayoutMath`), interactive drag/wheel scrollbar, eye-icon visibility pills, and full Legendary Tabs / Mod Tabs top navigation across Settings with container-safe switching (`BackpackOpenCoordinator.prepareForStandaloneScreen()`).

### Highlights in 0.8.2

- **Dual optional tab hosts (`HostSelector`).** Supports both **Legendary Tabs** (`legendarytabs` ≥ `1.20.1-2.0`) and **Mod Tabs** (`modtabs` ≥ `1.20.1-2.7.0-Forge` + MidnightLib). If both hosts are installed, Legendary Tabs owns the integration by default and leaves Mod Tabs untouched; pass `-Dsophisticatedtab.host=modtabs` to select Mod Tabs instead. If neither host is installed, Sophisticated Tab remains dormant (without crashing) and notifies the player once in chat on world join.
- **Curated Issue #1 deduplication & strictly read-only discovery.** Deduplicates bridged accessory slot views of the same physical backpack (`BackpackAliasDeduplicator`) without minting `contentsUuid` NBT tags onto unopened backpacks (`BackpackDiscovery` + `StorageLayout`), while keeping genuinely separate identical bags, multiple uninitialized bags, and linked storage endpoints distinct. Clicks revalidate physical/UUID/linked targets via `BackpackTargetResolver` before opening.
- **Over-8 backpack pagination & page-bounded drag.** Pre-registers up to **36** Legendary Tabs backpack slots (shared priority bucket `20`, Settings at `100`) and paginates Mod Tabs cleanly. Drag-and-drop on page 2+ reorders strictly within the visible page slice (`OrderMath.visibleBoundaryForPage` / `OrderMath.visibleBoundaryForVisualPage`).
- **Drag-and-drop, right-click context menu & Settings GUI.** Reorder with horizontal drag, right-click for `Open Backpack` / `Move Left` / `Move Right` / `Hide This Backpack`, or open Settings (gear tab, `Open Tab Settings`, and `Show/Hide Settings Tab` keybinds) to toggle bags, switch adaptive layout/max-tab cap, or reset/clean unused preferences.
- **Schema-v3 preferences.** Saved atomically under `config/sophisticatedtab/tab_preferences.json`, scoped per world save folder (singleplayer/LAN) or normalized server address + player UUID, with global `settingsTabHidden`, debounced/shutdown saves, backup & quarantine handling, and backwards compatibility with 0.8.0/0.8.1 v3 files.

The mod does **not** add a vanilla creative inventory category; Sophisticated Backpacks already provides one.

## Requirements (Forge 1.20.1 — see [docs/GETTING_STARTED.md](docs/GETTING_STARTED.md) for full 1.20.1 / 1.21.1 / 26.1.2 matrix)

- Minecraft `1.20.1`
- Forge `47.x` (`[47,48)`, built against `47.4.32`)
- Java `17`
- **Sophisticated Backpacks** (`[3.20.0,)`, verified against `3.26.27.2293` and `3.24.29.1603`) + **Sophisticated Core** (`[1.2.0,)`, verified against `1.5.50.2543` and `1.3.10.1552`) — mandatory (`[1.20.1]`)
- **At least one supported tab host (optional mods at load time, required at runtime for tabs):**
  - **Legendary Tabs** (`1.20.1-2.0`+, verified against `1.20.1-2.1`, [CurseForge file 9918610](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs/files/9918610))
  - **OR Mod Tabs** (`1.20.1-2.7.0-Forge`+, [CurseForge file 9453810](https://www.curseforge.com/minecraft/mc-mods/mod-tabs/files/9453810)) with **MidnightLib** `1.9.2` ([CurseForge file 7318663](https://www.curseforge.com/minecraft/mc-mods/midnightlib/files/7318663))

## Building

Pinned dependency coordinates and minimum version ranges live in `gradle.properties`.

```bash
./gradlew build
```

This runs unit tests, `verifyModDependencies`, and `verifyJarContents`, producing:
- `build/libs/sophisticatedtab-1.20.1-0.8.5.jar`
- `build/libs/sophisticatedtab-1.20.1-0.8.5-sources.jar`

## Running and verification suites

```bash
./gradlew runClient
./gradlew runClientSmoke
./gradlew runClientSmoke -Psophisticatedtab.host=modtabs
./gradlew runClientSmoke -Psophisticatedtab.host=both
./gradlew runClientSmoke -Psophisticatedtab.host=both -Psophisticatedtab.hostOverride=modtabs
./gradlew runClientSmoke -Psophisticatedtab.host=none
./gradlew runClientSmoke -Psophisticatedtab.packagedJar=true -Psophisticatedtab.keepExistingPrefs=true
./gradlew runServerSmoke -Psophisticatedtab.serverIsolation=true
```

For ForgeGradle `userdev` Mod Tabs runs, `build.gradle` uses MidnightLib `1.4.2-forge` from Modrinth Maven by default (`sophisticatedtab.devMidnightLibRefmap=true`) because MidnightLib `1.9.2` lacks a Mixin refmap for official dev mappings while running natively in production SRG Forge (`verifyModDependencies` still verifies against `1.9.2`). Development smoke fixtures are in `src/smoke/` and never ship in release jars.

## Documentation

Full player and modpack guides live in [docs/README.md](docs/README.md):

- [Getting Started](docs/GETTING_STARTED.md) — supported Minecraft/loader versions, dependency requirements, host selection, keybinds, and first 10 minutes
- [Tabs, Controls, and Settings](docs/TABS_AND_CONTROLS.md) — live `ItemStack` icons, active highlighting, >8 pagination, drag-to-reorder, context menus, and Settings GUI
- [Configuration](docs/CONFIGURATION.md) — `tab_preferences.json` schema v3 reference, world/player scoping, recovery files, and `1.21.1-0.8.0` client TOML options
- [Compatibility & 1.21.1 Port](docs/COMPATIBILITY.md) — Legendary Tabs vs Mod Tabs + MidnightLib, Curios/Accessories Issue #1 fix, server safety, and NeoForge 1.21.1 port notes
- [Pack Authors](docs/PACK_AUTHORS.md) — client config distribution, resource-pack overrides (`pack_format` 15 & 34), and inline JSON/TOML examples
- [FAQ & Troubleshooting](docs/FAQ.md) — common fixes and bug-report checklist

## Architecture

Sophisticated Tab is **client-only**. The `@Mod` entrypoint gates all client registration on `FMLEnvironment.dist == Dist.CLIENT`, and `ClientBootstrap` avoids direct classloading of either `sfiomn.legendarytabs.*` or `vodmordia.modtabs.*` so missing optional hosts never cause `NoClassDefFoundError`.

```
src/main/java/dev/otectus/sophisticatedtab/
├─ SophisticatedTab.java               # @Mod entrypoint
└─ client/
   ├─ ClientBootstrap.java             # Dist.CLIENT bootstrap, host selection, chat notice, tick/shutdown hooks
   ├─ backpack/                        # Target resolution, inventory-provider/linked adapters, open coordinator
   ├─ catalog/                         # Read-only discovery, alias deduplication, ordering, layout & snapshot service
   ├─ host/                            # HostKind, HostSelector, HostManager, TabHostBridge
   ├─ compat/
   │  ├─ legendarytabs/                # Legendary Tabs 2.0/2.1 integration (36-tab pool, sizing, attacher, suppressor)
   │  └─ modtabs/                      # Mod Tabs 2.7.0+ integration (provider, animated hitboxes, interaction, suppressor)
   ├─ input/                           # KeyBindings (Open Settings, Show/Hide Settings Tab)
   ├─ gui/                             # SettingsLayoutMath, textured context menus, BackpackSettingsScreen, theme/
   ├─ prefs/                           # Immutable PreferenceProfile, repository, v3 codec, scheduler, atomic store
   └─ util/                            # OrderMath (page-bounded drag math)

src/main/resources/assets/sophisticatedtab/
├─ gui/theme.json                      # Default vanilla GUI sprite/color layer (resource-pack overrideable)
├─ lang/en_us.json
└─ textures/gui/
   ├─ settings.png                     # 18x18 gear glyph
   ├─ settings_screen.png              # 256x256 vanilla-style Settings & context menu atlas
   └─ blank_icon.png                   # 18x18 transparent placeholder for item-rendered LT slots
```

## License

MIT — see [LICENSE](LICENSE). Includes MIT attribution in `META-INF/LEGENDARYTABS-LICENSE`.
