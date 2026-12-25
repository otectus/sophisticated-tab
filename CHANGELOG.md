# Changelog (NeoForge 26.1.2)

All notable changes to the **NeoForge 26.1.2** line of **Sophisticated Tab** are documented here.

## [Unreleased]

### Planned

- **Sub-backpack tabs** — enumerate nested backpacks (`BackpackContext$ItemSubBackpack`) instead of stopping at top-level only.

## [26.1.2-0.8.5] - 2026-12-25

### Added

- **Modernized NeoForge 26.1.2 to full `0.8.5` parity (Java 25 / Mod Tabs Forked 0.2.0+).** Upgraded the legacy `26.1.2-0.6.0` port to the complete `0.8.5` client architecture on Minecraft `26.1.2`, NeoForge `[26.1.2.76,26.2.0)` (tested `26.1.2.130`), **Sophisticated Backpacks** `3.26.29`+, **Sophisticated Core** `1.5.53`+, and optional **[Mod Tabs (Forked)](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked)** `26.1.2-0.2.0`+ (`modtabs` + **MidnightLib** `1.9.3+26.1-neoforge`).
- **Optional host & safe dormant mode.** `modtabs` is now an optional client dependency (`HostSelector` / `HostManager`): when no compatible tab host is installed, Sophisticated Tab stays dormant without crashing and displays a one-time 26.1.2-specific chat reminder on world join.
- **Vanilla-textured Settings GUI, top navigation strip & resource-pack themes.** Added the standalone 9-slice `BackpackSettingsScreen` and stratum-layered `AbstractTabContextMenu` (`GuiGraphicsExtractor` + `assets/sophisticatedtab/textures/gui/settings_screen.png` and layered `assets/sophisticatedtab/gui/theme.json`), featuring live strip ordering, `▲`/`▼` reorder buttons (`Shift`-click jumps to first/last), `Settings Tab: Shown/Hidden` toggle, `Max Tabs` (`All` or `1`–`36`), interactive scrollbar, persistent top-bar tab navigation across `InventoryScreen`, `BackpackScreen`, and `BackpackSettingsScreen`, **Mods → Sophisticated Tab → Config** recovery, and live in-screen `Open Tab Settings` / `Show/Hide Settings Tab` keybinds.
- **Schema-v3 atomic preferences.** Upgrades `config/sophisticatedtab/tab_preferences.json` to schema v3 (`v3:sp:<base64url(folder)>:<player-uuid>` and `v3:mp:<base64url(address)>:<player-uuid>`) with automatic one-time `tab_preferences.json.bak.pre-v3` backup and lazy migration of `0.6.0` schema-v2 profiles.

### Fixed

- **Physical alias deduplication vs. Ender-linked shared-storage endpoints.** Replaces `0.6.0` contents-UUID deduplication with `BackpackAliasDeduplicator` and `LinkedStorageAccess`: bridged accessory views of one physical bag collapse into a single tab, while separate identical bags, multiple unopened `*` UUID-less bags (never mutating unopened DataComponents), and Ender-linked carriers sharing one contents UUID remain distinct tabs with independent hide/order preferences, exact active-endpoint highlighting, and shared-group capacity propagation (`StorageLayoutMath.resolveLinkedLayout`).
- **Safe container lifecycle & cursor preservation.** `BackpackOpenCoordinator` revalidates physical/UUID/linked targets before and after quiet container teardown (`ServerboundContainerClosePacket` without `setScreen(null)` cursor recentering), conserving 2×2 crafting inputs and carried cursor items before sending `BackpackOpenPayload` via `ClientPacketDistributor`.
- **In-place 26.1.2 screen refresh & context-menu background rendering.** `ModTabsRowRefresher` rebuilds widgets in place via `Screen#rebuildWidgets()` so live inventory updates clear old widgets cleanly without invoking `Screen#removed()`, and `AbstractTabContextMenu` extracts both `parent.extractBackground(...)` and `parent.extractRenderState(...)` behind the dimmed popup stratum.
- **Normalized manifest version string.** Fixes the double-prefixed `26.1.2-26.1.2-0.6.0` manifest version from the initial port to `26.1.2-0.8.5`.

### Verified

- Verified 51 unit tests on Java 25, `verifyModDependencies` (`modtabs:26.1.2-0.2.0`, `midnightlib:1.9.3`, `sophisticatedbackpacks:3.26.29`, `sophisticatedcore:1.5.53`), `verifyJarContents` (`sophisticatedtab-26.1.2-0.8.5.jar`, 115 entries), `javap -v` physical-side bytecode isolation, dedicated-server isolation (`SERVER_PARITY_SMOKE_PASS`), and all 3 NeoForge 26.1.2 client smoke profiles (`neo2612-085-mt`, `neo2612-085-curios-packaged` with Curios `15.0.1+26.1.2`, and `neo2612-085-none` dormant mode) plus visual screenshot inspection.

## [26.1.2-0.6.0] - 2026-07-01

- Initial NeoForge 26.1.2 client port against Mod Tabs (Forked) `0.1.0` (`26.1.2-core`) and Java 25.
