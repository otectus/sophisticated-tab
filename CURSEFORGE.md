# Sophisticated Tab 0.8.5 for Minecraft 26.1.2 NeoForge

**Modernized 26.1.2 release bringing full `0.8.5` parity to Minecraft 26.1.2 (Java 25) with [Mod Tabs (Forked)](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked) `0.2.0`+.**

## What's New in 26.1.2-0.8.5 (vs. 26.1.2-0.6.0)

- **Full `0.8.5` feature parity on Java 25** — Physical alias deduplication (`BackpackAliasDeduplicator`, verified with Curios `15.0.1+26.1.2`), per-endpoint **Ender-linked** backpack tabs with shared-group capacity propagation (`LinkedStorageAccess` + `StorageLayoutMath`), strictly read-only discovery (never mutating unopened backpack DataComponents), safe container transitions without cursor recentering, page-bounded drag-and-drop across rotated/RTL Mod Tabs bars, and optional-host dormant safety.
- **Vanilla-textured Settings GUI, top tabs & resource-pack themes** — 9-slice `BackpackSettingsScreen` and stratum-layered `AbstractTabContextMenu` (`GuiGraphicsExtractor` + `settings_screen.png` and `gui/theme.json`), `▲`/`▼` reorder buttons (`Shift`-click jumps to first/last), `Max Tabs` (`All` or `1`–`36`), `Settings Tab: Shown/Hidden`, **Mods → Sophisticated Tab → Config** button recovery, live in-screen **Open Tab Settings** / **Show/Hide Settings Tab** keybinds, and schema-v3 `tab_preferences.json` persistence (migrating `0.6.0` v2 profiles with automatic backup).

## Requirements (NeoForge 26.1.2 ONLY — do NOT install 1.20.1/1.21.1 host jars)

- **Minecraft `26.1.2`**, **Java 25**, **NeoForge `26.1.2.76`+** (`[26.1.2.76,26.2.0)`, tested `26.1.2.130`)
- **Required:** **Sophisticated Backpacks `3.26.29`+** (tested `26.1.2-3.26.29.2300`) + **Sophisticated Core `1.5.53`+** (tested `26.1.2-1.5.53.2545`)
- **Tab Host (optional at load time, required at runtime for tabs; client-only):**
  - **[Mod Tabs (Forked)](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked) `26.1.2-0.2.0`+** ([CurseForge file 8416705](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked/files/8416705))
  - **Transitive host requirement:** **[MidnightLib](https://modrinth.com/mod/midnightlib/version/1.9.3+26.1-neoforge) `1.9.3+26.1-neoforge`**
  - *Note:* Legendary Tabs and upstream Vodmordia Mod Tabs do not publish `26.1.2` builds. Never install 1.20.1/1.21.1 host jars on 26.1.2, and never install upstream Mod Tabs alongside Mod Tabs (Forked) (both expose mod ID `modtabs`).

**Client-only addon:** Dedicated servers do not need Sophisticated Tab, and the jar loads safely as a no-op if left on a dedicated server.
