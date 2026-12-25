# Compatibility and Port Notes

Sophisticated Tab integrates cleanly with supported inventory-tab hosts, accessory slot mods, and Sophisticated Backpacks' ecosystem while remaining strictly **client-only** and safe on dedicated servers.

## Tab host integrations

Sophisticated Tab does not draw its own standalone tab framework—it attaches backpack tabs to an existing tab host mod.

| Host | Mod ID | Supported versions | Runtime extra | Status in `0.8.5` |
|---|---|---|---|---|
| **Legendary Tabs** | `legendarytabs` | `1.20.1-2.0`+ (tested `2.1`) / `1.21.1-2.0`+ (tested `2.0`) | None | Optional on `1.20.1` & `1.21.1`; default host if both are installed |
| **Mod Tabs** *(Vodmordia)* | `modtabs` | `1.20.1-2.7.0-Forge`+ / `1.21.1-2.7.0-Neoforge`+ | **MidnightLib** (`1.9.2` on 1.20.1 / `1.10.1` on 1.21.1) | Optional on `1.20.1` & `1.21.1`; auto-selected if LT is absent, or via `-Dsophisticatedtab.host=modtabs` |
| **[Mod Tabs (Forked)](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked)** *(otectus, LGPL-2.1)* | `modtabs` | `26.1.2-0.2.0`+ ([file 8416705](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked/files/8416705)) | **MidnightLib** (`1.9.3+26.1-neoforge`) | Optional on `26.1.2` (only supported 26.1.2 host; never co-install with upstream Mod Tabs) |

### Host selection and isolation (`HostSelector`)

- **One active host at a time:** `ClientBootstrap` selects at most one owner (`LEGENDARY_TABS`, `MOD_TABS`, or `NONE`). When both Legendary Tabs and Mod Tabs are installed, Legendary Tabs owns the backpack integration and Mod Tabs is left untouched unless `-Dsophisticatedtab.host=modtabs` (or `mod_tabs`) is passed.
- **Bytecode isolation:** `ClientBootstrap` never imports `sfiomn.legendarytabs.*` or `vodmordia.modtabs.*` classes directly, so missing an optional host never causes a `NoClassDefFoundError`.
- **No host installed (`NONE`):** Sophisticated Tab remains dormant without crashing and displays a single chat notice (`message.sophisticatedtab.missing_host`) upon joining a world.

### Legendary Tabs specifics (`0.8.2+`)

- **36-slot pool & pagination:** Pre-registers `sophisticatedtab_backpack_0`–`35` in a single shared priority bucket (`20`, preserving index order so third-party/data-driven tabs never split the backpack group), `sophisticatedtab_back_to_inventory` (priority `10`), and `sophisticatedtab_settings` (priority `100`). Over 8 bags paginate via Legendary Tabs' `NextTabsButton`.
- **Multi-screen attachment (`TabScreenAttacher`) & Settings strip (`0.8.3`):** Reads `TabsMenu.resolveScreenIdentity(screen)` (which unwraps FTB-style wrapper screens) and attaches tabs to every screen where Legendary Tabs already registered a tab bar—such as `InventoryScreen`, `BackpackScreen`, Curios screens, and Legendary Survival Overhaul screens—without creating strips on unregistered chest screens. In `0.8.3`, `LegendaryTabsCompat` and `TabScreenAttacher` also register `BackpackSettingsScreen.class` (via `tabHostWidth`/`tabHostHeight`), mirror Inventory mod tabs onto it, and keep tab positions aligned with `panelLeft()`/`panelTop()` so the Settings GUI keeps the full top navigation strip.
- **Duplicate suppression (`RedundantTabSuppressor`):** Runs on `ScreenEvent.Init.Post` at `EventPriority.HIGHEST` (ahead of widget creation, and re-running after `TabRegistry.reloadTabs()` on world join and `/reload`) to remove:
  1. Legendary Tabs' built-in data-driven `sophisticated_backpacks` tab (`DataDrivenTabBase`, id `sophisticated_backpacks`) on any screen hosting `BackpackTab`.
  2. Legendary Tabs' built-in `InventoryTab` exclusively on `BackpackScreen`, preventing a duplicate return button while keeping `BackToInventoryTab`'s close-first desync fix.

### Mod Tabs and MidnightLib specifics

- **Dynamic provider (`ModTabsBackpackProvider`) & Settings strip (`0.8.3`):** Contributes one `ModTabsBackpackTab` per visible carried bag plus `ModTabsSettingsTab` on every screen where Mod Tabs builds a tab bar (`0.8.2+`), or on `InventoryScreen` and `BackpackScreen` (`1.21.1-0.8.0`). In `0.8.3`, `ModTabsCompat` (and `ModTabsSuppressor`) also register `BackpackSettingsScreen.class` with `tabHostWidth`/`tabHostHeight` so `ModTabsBackpackProvider` renders the full mirrored top navigation tab strip on the Settings GUI as well.
- **Built-in tab suppression (`ModTabsSuppressor`):** Sets `Config.Baked.sophisticatedBackpacksTabEnabled = false` at startup and re-applies it on `ScreenEvent.Init.Pre` so saving Mod Tabs' config screen (which triggers MidnightLib to re-bake config values) does not permanently restore Mod Tabs' generic single backpack tab.
- **High-priority input (`ModTabsInteractionHandler`):** Intercepts clicks at `EventPriority.HIGHEST` (ahead of Mod Tabs' own `HIGH`-priority screen handler) while standing down whenever `TabsMenu.isEditing(screen)` is active.
- **Mod Tabs visual editor limitation:** Mod Tabs' `GlobalSettingsPanel` only shows tabs annotated `@TabConfig` and persists toggles via reflection on hard-coded `ModTabsConfig` fields. External `DynamicTabProvider` tabs are excluded by design so toggles cannot silently revert; use Sophisticated Tab's right-click menus and gear Settings screen instead.
- **MidnightLib dev-workspace note:** In Forge `1.20.1`, MidnightLib `1.9.2` runs natively in production SRG Forge, while ForgeGradle `userdev` development runs use MidnightLib `1.4.2-forge` (`sophisticatedtab.devMidnightLibRefmap=true`) because `1.9.2` lacks an official-mapping Mixin refmap.

## Equipment and sister-mod compatibility

| Mod | Support | Notes |
|---|---|---|
| **Sophisticated Backpacks & Core** | Required | Uses `PlayerInventoryProvider` via `BackpackInventoryAccess` (`MethodHandle` bridging `void` and `boolean` `runOnBackpacks` return types). `LinkedStorageAccess` and `StorageLayoutMath.resolveLinkedLayout` safely distinguish multiple Ender-linked endpoints, read synced `ClientLinkedStorageContents` / carried primary-carrier capacities without mutating unopened stacks, and skip cleanly on legacy Core builds (`1.3.10.1552` on 1.20.1 / `1.4.89` on 1.21.1) without linked storage. |
| **Curios API** | Full | Tested on Forge `5.14.1+1.20.1`, NeoForge `9.6.1` (`1.21.1`), and NeoForge `15.0.1+26.1.2` (`26.1.2`). Discovered automatically via Sophisticated Backpacks' Curios handler. |
| **Accessories + Accessories Compatibility Layer** | Full (NeoForge `1.21.1`) | Tested on `1.21.1` with Accessories `1.1.0-beta.54` + `accessories_compat_layer` `0.1.13` + Curios `9.6.1` + `owo` + JEI/MezzConfig. `BackpackAliasDeduplicator` fixes **Issue #1** by collapsing bridged `accessories` ↔ `curios` duplicates of one equipped bag without merging separate identical bags. *(Note: `accessories_compat_layer` has no 1.20.1 Forge release, and `accessories-neoforge-1.0.0-beta.49+1.20.1.jar` fails in ForgeGradle `userdev` due to its bundled Fabric refmap.)* |
| **Cosmetic Armor Reworked** | Supported via SB | Any equipped backpack exposed by Sophisticated Backpacks' `PlayerInventoryProvider` is discovered and openable. |
| **JEI, Sophisticated Storage, Traveler's Backpack, Legendary Survival Overhaul** | Full coexistence | Verified together on `1.20.1-0.8.2+`. Sophisticated Tab only manages Sophisticated Backpacks tabs and leaves Traveler's Backpack / Backpacked / other mod tabs untouched. |

## Client/server sync and dedicated servers

- **Client-only addon:** `SophisticatedTab` gates client registration on `FMLEnvironment.dist == Dist.CLIENT` on both Forge `1.20.1` and NeoForge `1.21.1` (declaring `displayTest="IGNORE_SERVER_VERSION"` in Forge `mods.toml`; NeoForge requires no version match when zero network payloads are registered).
- **Zero custom packets:** Clicking a tab sends vanilla `ServerboundContainerClosePacket` (only when crafting-grid items, carried cursor stacks, or open containers need cleanup) followed by Sophisticated Backpacks' own `BackpackOpenMessage` (`1.20.1`) or `BackpackOpenPayload` (`1.21.1`).
- **Safe on servers:** Servers do not need Sophisticated Tab installed. If placed in a dedicated server's `mods/` folder, it loads cleanly with zero server-side hooks or crashes (`SERVER_PARITY_SMOKE_PASS`).

---

## 1.21.1 and 26.x NeoForge port notes

Sophisticated Tab maintains feature parity across **`1.20.1-0.8.5` (Forge / Java 17)**, **`1.21.1-0.8.5` (NeoForge / Java 21)**, and **`26.1.2-0.8.5` (NeoForge / Java 25)**, alongside a staged **`26.2-0.8.5`** target (`neoforge-26.2/`, gated on publishing `Mod Tabs (Forked) 26.2-0.3.0` to CurseForge first):

| Aspect | `1.20.1-0.8.5` (Forge) | `1.21.1-0.8.5` (NeoForge) | `26.1.2-0.8.5` (NeoForge) |
|---|---|---|---|
| **Loader & Java** | Forge `47.x` (`47.4.32`), Java `17`, ForgeGradle `6.0.54` | NeoForge `[21.1.248,21.2)` (`21.1.268`), Java `21`, ModDevGradle `2.0.151` | NeoForge `[26.1.2.76,26.2.0)` (`26.1.2.130`), Java `25`, ModDevGradle `2.0.151` |
| **Metadata & `pack_format`** | `META-INF/mods.toml`, `pack_format: 15` | `META-INF/neoforge.mods.toml`, `pack_format: 34` | `META-INF/neoforge.mods.toml`, `min_format: [84, 0]` |
| **Supported Tab Hosts** | Legendary Tabs OR Mod Tabs (`HostSelector`) | Legendary Tabs OR Mod Tabs (`HostSelector`) | Mod Tabs (Forked) `26.1.2-0.2.0`+ (`HostSelector`, optional) |
| **Backpack Wrapper & Open Packet** | `stack.getCapability(...)`, `BackpackOpenMessage` via `SBPPacketHandler` | `BackpackWrapper.fromStack(stack)`, `BackpackOpenPayload` via `PacketDistributor` | `BackpackWrapper.fromStack(stack)`, `BackpackOpenPayload` via `ClientPacketDistributor` |
| **Linked Storage Endpoint & Capacity** | `LinkedStorageStackData.getEndpoint(stack)` + `ClientLinkedStorageContents` / primary-group propagation | `ModCoreDataComponents.LINKED_STORAGE_ENDPOINT` + `ClientLinkedStorageContents` / primary-group propagation | `ModCoreDataComponents.LINKED_STORAGE_ENDPOINT` + `ClientLinkedStorageContents` / primary-group propagation |
| **Issue #1 Alias Deduplication** | `BackpackAliasDeduplicator` + `BackpackInventoryAccess` | `BackpackAliasDeduplicator` + `BackpackInventoryAccess` | `BackpackAliasDeduplicator` + `BackpackInventoryAccess` |
| **Preferences & Recovery** | `tab_preferences.json` schema **v3** + `Mods → Config` + in-screen keybinds | `tab_preferences.json` schema **v3** + `Mods → Config` + in-screen keybinds | `tab_preferences.json` schema **v3** + `Mods → Config` + in-screen keybinds |

### Key NeoForge 1.21.1 technical changes

- **Event bus & lifecycle:** `FMLJavaModLoadingContext` and `MinecraftForge.EVENT_BUS` moved to constructor-injected `IEventBus` and `NeoForge.EVENT_BUS`; `TickEvent.ClientTickEvent` (`Phase.END`) became `ClientTickEvent.Post`.
- **Screen rendering & scrolling:** In `0.8.3`, `BackpackSettingsScreen` is a standalone `Z = 0` screen (not an `OVERLAY_Z = 400` overlay over a dimmed parent—`OVERLAY_Z = 400.0f` now lives only on `AbstractTabContextMenu`). On `1.21.1`, it calls `renderTransparentBackground(graphics)` at the start of `render(...)` and overrides `renderBackground(...)` as a no-op so `Screen.super.render(...)` does not paint a second blur/background over the panel and top tabs; `mouseScrolled` takes `(mouseX, mouseY, scrollX, scrollY)`.
- **ResourceLocation & DataComponents:** `ResourceLocation.tryBuild` became `ResourceLocation.fromNamespaceAndPath`, and stack identity/linked-endpoint checks read `stack.getComponents()` instead of `stack.getTag()`.
