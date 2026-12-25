# Sophisticated Tab 0.8.5 - NeoForge 1.21.1

Adds per-backpack navigation tabs for **Sophisticated Backpacks** to **Legendary Tabs** or **Mod Tabs**, showing each carried backpack's live `ItemStack` icon, active highlight, and one-click access to that exact bag.

## Highlights in 0.8.5

- **Mod-list `Config` button & live in-screen `Open Tab Settings` recovery.** Registers `IConfigScreenFactory` so **Mods → Sophisticated Tab → Config** opens `BackpackSettingsScreen` directly when both keybinds are unbound, and supports pressing **Open Tab Settings** (`key.sophisticatedtab.openSettings`) live while `InventoryScreen`, `BackpackScreen`, `BackpackSettingsScreen`, or other container screens are open.
- **Ender-linked secondary backpack capacity & pre-close target safety.** `LinkedStorageAccess`, `BackpackDiscovery`, and `StorageLayoutMath.resolveLinkedLayout` propagate authoritative shared-group capacity across carried Ender-linked endpoints without mutating unopened DataComponents, and `BackpackOpenCoordinator.openBackpack` validates target presence before running `closeQuietly` (as well as re-resolving afterward).

## Highlights in 0.8.4

- **Full Settings strip management.** `BackpackSettingsScreen` lists carried backpacks in live strip order with in-row up/down reorder buttons (`Shift`-click moves to first/last for cross-page reordering), wires `maxBackpackTabs` (`All` or `1`–`36`, raising `MAX_BACKPACK_TAB_POOL` to `36`), and provides an in-screen **Settings Tab: Shown/Hidden** toggle.
- **Container-exit & stale-target safety.** Escaping `BackpackSettingsScreen` when its return backpack vanished or when opened from a non-inventory container screen (such as Curios) returns cleanly to `InventoryScreen`, and stale `BackpackTabContextMenu` opens dismiss cleanly.
- **Mod Tabs 2.7.0 full layout & pagination parity.** `ModTabsInteractionHandler` preserves pagination via `TabsMenu.markScreenOpenedViaTab`, supports rotated tab bars and `TabOrder.RIGHT_TO_LEFT` (`OrderMath.visibleBoundaryForVisualPage`), honors Mod Tabs' 1500 ms edit-mode long-press, and reconciles stale `containerMenu` after Mod Tabs' `InventoryTab` opens `InventoryScreen`.
- **Live in-screen keybind, discovery & persistence hardening.** `Show/Hide Settings Tab` now works live inside container screens and Settings via `ScreenEvent.KeyPressed.Pre` (ignoring focused text boxes and Mod Tabs edit mode). `TabScreenAttacher` avoids repeat `addTabToScreen` log spam, `BackpackTab` shares priority bucket `20`, `BackpackDiscovery` honors `ModCoreDataComponents.NUMBER_OF_INVENTORY_SLOTS`, `BackpackAliasDeduplicator` handles Curios↔Accessories renamed slot aliases (`body`↔`cape`, `head`↔`hat`, `hands`↔`hand`, `bracelet`↔`wrist`, `curio`↔`any`), `GuiThemeLoader` isolates malformed sprites per entry, and `PreferenceSaveScheduler` runs migration backups off the render thread with thread-safe shutdown flushing.

## Highlights in 0.8.3

- **Vanilla-style textured Settings GUI & persistent top tabs.** `BackpackSettingsScreen` and `AbstractTabContextMenu` now use a vanilla-beveled `256×256` texture sheet (`assets/sophisticatedtab/textures/gui/settings_screen.png`) and resource-pack-layerable theme schema (`assets/sophisticatedtab/gui/theme.json`), featuring responsive row sizing (`SettingsLayoutMath`), interactive drag/wheel scrollbar, eye-icon visibility pills, and full Legendary Tabs / Mod Tabs top navigation across Settings with container-safe switching (`BackpackOpenCoordinator.prepareForStandaloneScreen()`).

## Highlights in 0.8.2

- **Dual optional tab hosts (`HostSelector`).** Works with **Legendary Tabs** (`1.21.1-2.0`+) or **Mod Tabs** (`1.21.1-2.7.0-Neoforge`+ with MidnightLib `1.10.0`). Both hosts are optional mod dependencies at load time: if both are installed, Legendary Tabs is selected by default (leaving Mod Tabs untouched) unless `-Dsophisticatedtab.host=modtabs` is set. When neither host is present, Sophisticated Tab stays dormant and warns once in chat on world join.
- **Issue #1 deduplication & strictly read-only discovery.** Deduplicates shared physical stacks across **Accessories** (`1.1.0-beta.54` + `accessories_compat_layer` `0.1.13`) and **Curios** (`9.6.1`) without creating phantom duplicates (`BackpackAliasDeduplicator`), while preserving distinct tabs for genuinely separate identical bags, multiple uninitialized UUID-less bags, and distinct linked storage endpoints (`LinkedStorageAccess`). `BackpackDiscovery` never calls mutating inventory/row helpers that mint `contentsUuid` DataComponents.
- **Over-8 backpack pagination & page-bounded drag.** Supports up to **36** Legendary Tabs backpack pool slots (shared priority bucket `20`) and Mod Tabs pagination (`ModTabsBackpackProvider`). Page-2 drag reordering stays strictly bounded to the current visible page via `OrderMath.visibleBoundaryForPage` / `OrderMath.visibleBoundaryForVisualPage`, and `ModTabsInteractionHandler` aligns with Mod Tabs' animated/scaled/rotated hitboxes at `EventPriority.HIGHEST` (respecting `TabsMenu.isEditing(screen)`).
- **Host-agnostic preferences & open safety.** Click-time `BackpackTargetResolver` revalidation, close-before-open crafting/cursor cleanup without mouse recenters, right-click context menus, Settings screen with adaptive layout controls, unbound `Open Tab Settings` / `Show/Hide Settings Tab` keybindings, and schema-v3 `tab_preferences.json` persistence remain compatible with 0.8.0 and 0.8.1 profiles.

## Requirements

| Component | Minimum floor | Pinned build/test version |
| --- | --- | --- |
| Minecraft | `1.21.1` | `1.21.1` |
| Java | `21` | `21` |
| NeoForge | `21.1.248` (`[21.1.248,21.2)`) | `21.1.268` |
| Sophisticated Backpacks | `3.25.78` | `3.26.27` |
| Sophisticated Core | `1.4.89` | `1.5.52` |
| Legendary Tabs *(optional, either host)* | `1.21.1-2.0` | `1.21.1-2.0` |
| Mod Tabs + MidnightLib *(optional, either host)* | `1.21.1-2.7.0-Neoforge` | `1.21.1-2.7.0-Neoforge` + MidnightLib `1.10.1` |

Install `sophisticatedtab-1.21.1-0.8.5.jar` along with Sophisticated Backpacks/Core and your chosen tab host in the client's `mods` folder. Servers do not need Sophisticated Tab, and the jar loads safely on dedicated servers even if client tab hosts and Sophisticated mods are absent.

## Preferences

Preferences are stored at `config/sophisticatedtab/tab_preferences.json` using schema v3: profiles are scoped per world save folder or normalized server address + player UUID, keyed by contents UUID (or linked physical key), with atomic writes, debounce, retries, and logout/shutdown flushes. Existing 0.8.0 and 0.8.1 preference files remain valid and retain existing profiles.

## Build and verify

```bash
./gradlew build
./gradlew runClient
./gradlew runClientSmoke
./gradlew runClientSmoke -Psophisticatedtab.host=modtabs
./gradlew runClientSmoke -Psophisticatedtab.packagedJar=true -Psophisticatedtab.keepExistingPrefs=true
./gradlew runServerSmoke -Psophisticatedtab.serverIsolation=true
```

Build outputs:
- `build/libs/sophisticatedtab-1.21.1-0.8.5.jar`
- `build/libs/sophisticatedtab-1.21.1-0.8.5-sources.jar`

All 52 unit tests, `verifyModDependencies`, `verifyJarContents`, bytecode host isolation, dedicated-server isolation (`SERVER_PARITY_SMOKE_PASS`), and all 8 NeoForge 1.21.1 client smoke suites (including the exact 10-mod GitHub Issue #1 stack under both Legendary Tabs and Mod Tabs, standalone Accessories, standalone Curios, dual-host default/override, and dormant no-host mode) pass.

## License

MIT — includes MIT attribution for Legendary Tabs icon conventions in `META-INF/LEGENDARYTABS-LICENSE`. Upstream classes are never bundled.
