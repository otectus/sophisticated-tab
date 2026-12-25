# FAQ and Troubleshooting

## Installation and tab hosts

**Why did I see `[Sophisticated Tab] No supported tab host mod ... was detected` in chat?**
Sophisticated Tab is an addon for a tab host mod rather than a standalone tab bar. Install a compatible host for your Minecraft version—**Legendary Tabs** (`2.0`+) or **Mod Tabs** (`2.7.0`+ alongside **MidnightLib**) on `1.20.1` / `1.21.1`, or **[Mod Tabs (Forked)](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked)** (`26.1.2-0.2.0`+ alongside **MidnightLib** `1.9.3+26.1-neoforge`) on `26.1.2`—then restart the game. Never install 1.20.1/1.21.1 host jars on 26.1.2, and never install both upstream Mod Tabs and Mod Tabs (Forked) together. Until a valid host is installed, Sophisticated Tab stays dormant without crashing.

**What happens if both Legendary Tabs and Mod Tabs are installed?**
By default, `HostSelector` gives ownership to **Legendary Tabs** and leaves Mod Tabs untouched so you do not get duplicate backpack tabs. To force **Mod Tabs** instead when both are installed, add `-Dsophisticatedtab.host=modtabs` to your launcher JVM arguments.

**Do I need MidnightLib?**
Only when using **Mod Tabs**. Mod Tabs depends on MidnightLib at runtime for its own configuration system. If you use **Legendary Tabs**, MidnightLib is not needed.

**Do dedicated servers need Sophisticated Tab?**
No. Sophisticated Tab is completely **client-only** (`@Mod` gated on `Dist.CLIENT`, with `IGNORE_SERVER_VERSION` on `1.20.1` / `1.21.1-0.8.0` and zero network payloads on `1.21.1-0.8.3`). Players can connect to any server that has **Sophisticated Backpacks** and **Sophisticated Core** installed. If you accidentally leave the Sophisticated Tab jar inside a dedicated server's `mods/` folder, it loads harmlessly and does nothing.

## Missing, duplicate, or `*` tabs

**Why does a newly crafted backpack show `*` in Settings and refuse to hide or drag?**
Sophisticated Backpacks does not assign a `contentsUuid` to a backpack item until it is opened for the first time, and Sophisticated Tab refuses to mutate unopened backpack data during inventory scans. Open that backpack once—it will receive its UUID from Sophisticated Backpacks and immediately become drag-reorderable and hideable.

**Why did equipping one backpack in an Accessories/Curios slot show two tabs on older versions?**
When **Accessories**, **Curios**, and **Accessories Compatibility Layer** (`accessories_compat_layer`) run together, both APIs expose the same equipped back slot. In `0.8.2+`, `BackpackAliasDeduplicator` merges bridged views of the same physical slot automatically into one tab while keeping two genuinely separate identical bags (e.g., one in your back slot and one in your main inventory) as two distinct tabs.

**Mod Tabs' built-in single "Sophisticated Backpacks" tab came back after I edited Mod Tabs' settings.**
Sophisticated Tab suppresses Mod Tabs' generic backpack tab (`Config.Baked.sophisticatedBackpacksTabEnabled = false`), but saving Mod Tabs' config screen makes MidnightLib re-bake its config in memory. `ModTabsSuppressor` re-applies the suppression on every screen init (`ScreenEvent.Init.Pre`), so reopening the screen clears the duplicate automatically.

**Why don't backpacks stored inside another backpack get tabs?**
Sophisticated Tab intentionally enumerates only **top-level** carried backpacks (`BackpackContext.Item` excluding `ItemSubBackpack`), and only highlights tabs for top-level carried bags (not placed backpack blocks or nested sub-backpacks).

**Why don't Sophisticated Tab's tabs show up inside Mod Tabs' visual tab-layout editor?**
Mod Tabs' `GlobalSettingsPanel` only discovers tabs annotated with `@TabConfig` and persists toggles via reflection against hard-coded fields inside `ModTabsConfig`, while `DynamicTabProvider` tabs are contributed dynamically per screen init. Use Sophisticated Tab's own right-click context menus and gear Settings screen instead.

## Controls, hiding, and layout

**I hid the Settings gear tab and now I cannot reach Settings!**
- **In `0.8.5+`:** Open **Mods → Sophisticated Tab → Config** in-game, bind **Open Tab Settings** or **Show/Hide Settings Tab** under **Options → Controls → Key Binds → Sophisticated Tab** (both work while menus are open), or set `"settingsTabHidden": false` in `config/sophisticatedtab/tab_preferences.json`.
- **In `0.8.2`–`0.8.4`:** Bind **Open Tab Settings** or **Show/Hide Settings Tab** under **Options → Controls → Key Binds → Sophisticated Tab**, or close the game and set `"settingsTabHidden": false` in `config/sophisticatedtab/tab_preferences.json`.
- **In `1.21.1-0.8.0`:** Open **Mods → Sophisticated Tab → Config → Tabs** and set `showSettingsTab = true`, edit `config/sophisticatedtab-client.toml`, or use the **Open Tab Settings** / **Show/Hide Settings Tab** keybinds.

**How do I recover a hidden backpack?**
Hidden backpacks are never modified or deleted—only their tab is suppressed. You can still open any carried backpack with Sophisticated Backpacks' own hotkey (default `B`), or open the Sophisticated Tab **Settings** screen and click the red **Hidden** eye-icon toggle pill on that backpack's row (or click **Reset Hidden** twice).

**Dragging a tab on page 2 doesn't move it onto page 1.**
When carrying more than one page of backpacks (>8), horizontal drag-and-drop reorders strictly within the current visible page slice (`OrderMath.visibleBoundaryForPage`) so dragging on page 2 never unexpectedly shifts tabs on page 1. Use **Reset Order** or adjust tabs on page 1 if you want to reorganize across pages.

## Preferences and upgrades

**My `config/sophisticatedtab/` folder has a `.broken.<timestamp>` or `.bak.pre-v3` file.**
- `tab_preferences.json.bak.pre-v3`: A one-time automatic backup created before migrating an older v2 preference profile into schema v3.
- `tab_preferences.json.broken.<timestamp>`: Created if `tab_preferences.json` could not be parsed as valid JSON; Sophisticated Tab moved the unreadable file aside instead of silently overwriting it and started a clean file.

**The log says `tab_preferences.json was written by a newer version of Sophisticated Tab`.**
If you downgrade Sophisticated Tab after a newer release wrote a higher `version` number into `tab_preferences.json`, Sophisticated Tab loads the file **read-only** for that session so it will not strip newer fields. Update Sophisticated Tab back to the newer version or move the file aside to make changes.

## Reporting a bug

When opening an issue at the [issue tracker](https://github.com/otectus/sophisticated-tab/issues), include:

1. Minecraft version, loader (`Forge` or `NeoForge`) and exact loader version.
2. Exact versions of `sophisticatedtab`, `sophisticatedbackpacks`, `sophisticatedcore`, and your tab host (`legendarytabs` or `modtabs` + `midnightlib`), plus `curios` / `accessories` / `accessories_compat_layer` if installed.
3. Whether `-Dsophisticatedtab.host` was set.
4. Your client `logs/latest.log`.
5. Steps to reproduce (and if related to ordering/hiding, note whether the backpack had a `*` marker in Settings).
