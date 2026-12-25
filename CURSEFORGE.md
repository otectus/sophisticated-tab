# Sophisticated Tab

**One-click navigation tabs for every Sophisticated Backpack you carry — strictly client-only, supporting Forge 1.20.1, NeoForge 1.21.1, and NeoForge 26.1.2 with live `ItemStack` icons, Ender-linked endpoint support, Curios/Accessories alias deduplication, drag-to-reorder, pagination, and per-world settings.**

Sophisticated Tab is a fast, **100% client-only** UI convenience add-on for [Sophisticated Backpacks](https://www.curseforge.com/minecraft/mc-mods/sophisticated-backpacks). Carry one backpack or 36+ across your main inventory, offhand, chest armor, and Curios/Accessories slots: each physical bag gets its own live `ItemStack` tab (showing tier, dye colors, and custom name), opens that exact backpack or Ender-linked carrier using Sophisticated Backpacks' native server-validated packet, and remembers your hidden/ordered layout per world or server.

> **Client-Only Addon · MIT Licensed · Dedicated servers do NOT need Sophisticated Tab installed**

---

## Features (`0.8.5`)

- **One physical backpack, one tab** — Deduplicates bridged Curios/Accessories slot views of the same equipped bag (`BackpackAliasDeduplicator`, resolving GitHub Issue #1) without mutating unopened backpack NBT or DataComponents, while keeping separate identical bags, multiple unopened bags, and **Ender-linked** backpacks sharing storage as individually selectable tabs with accurate shared-group capacity and active-endpoint highlighting.
- **Safe server-authoritative switching** — Revalidates targets on click and flushes occupied 2×2 crafting grids and carried cursor stacks via native container close before opening (`BackpackOpenCoordinator`) without warping/recentering your mouse cursor.
- **Flexible tab-host integration** — Supports **Legendary Tabs** or **Mod Tabs** (+ MidnightLib) on `1.20.1` & `1.21.1` (auto-selecting whichever is installed, defaulting to Legendary Tabs if both are present unless `-Dsophisticatedtab.host=modtabs` is passed), and **[Mod Tabs (Forked)](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked)** (`0.2.0`+ + MidnightLib) on `26.1.2`. If no compatible tab host is installed, Sophisticated Tab stays safely dormant and shows a one-time chat reminder instead of crashing.
- **Pagination, drag-reorder, context menus & textured Settings GUI** — Supports up to **36** Legendary Tabs backpack slots and paginated/rotated/RTL Mod Tabs bars with page-bounded horizontal drag-and-drop, right-click actions (`Open Backpack`, `Move Left`, `Move Right`, `Hide This Backpack`), and a vanilla-textured **Settings** screen (themeable by resource packs via `settings_screen.png` and `gui/theme.json`, including Stoneborn Compat) with `▲`/`▼` buttons (`Shift`-click jumps to start/end), `Max Tabs` cap, and `Settings Tab: Shown/Hidden`.
- **Easy Settings recovery** — Reach Settings via the gear tab, **Mods → Sophisticated Tab → Config**, or the unbound **Open Tab Settings** / **Show/Hide Settings Tab** keybinds (both work live in gameplay and while Inventory, Backpack, or Settings menus are open).
- **Per-(world/server × player) persistence** — Atomic schema-v3 `config/sophisticatedtab/tab_preferences.json` storage with automatic migration backups and logout/shutdown flushes.

---

## Requirements by Minecraft Version (Dependency Contract Matrix)

> **Important:** Install the files matching your **exact Minecraft version and mod loader**. Do **not** install 1.20.1 or 1.21.1 tab-host jars on 26.1.2, and never install both upstream *Mod Tabs* and *Mod Tabs (Forked)* together (both use mod ID `modtabs`).

| Target Build | Java & Loader Range | Required Mods (`sophisticatedbackpacks` + `sophisticatedcore`) | Supported Tab Host (**install ONE**; client-only) | Missing-Host Behavior |
|---|---|---|---|---|
| **Forge 1.20.1**<br>`sophisticatedtab-1.20.1-0.8.5.jar` | **Java 17**<br>Forge `[47,48)`<br>*(tested `47.4.32`)* | **[Sophisticated Backpacks](https://www.curseforge.com/minecraft/mc-mods/sophisticated-backpacks)** `3.20.0`+ *(tested `3.26.27.2293`)*<br>**[Sophisticated Core](https://www.curseforge.com/minecraft/mc-mods/sophisticated-core)** `1.2.0`+ *(tested `1.5.50.2543`)* | **Option A (default):** **[Legendary Tabs](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs)** `1.20.1-2.0`+ *([2.1 file 9918610](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs/files/9918610))*<br>**Option B:** **[Mod Tabs](https://www.curseforge.com/minecraft/mc-mods/mod-tabs)** `1.20.1-2.7.0-Forge`+ *([file 9453810](https://www.curseforge.com/minecraft/mc-mods/mod-tabs/files/9453810))* + **[MidnightLib](https://www.curseforge.com/minecraft/mc-mods/midnightlib)** `1.9.2` *([file 7318663](https://www.curseforge.com/minecraft/mc-mods/midnightlib/files/7318663))* | Safe dormant mode + one-time chat notice |
| **NeoForge 1.21.1**<br>`sophisticatedtab-1.21.1-0.8.5.jar` | **Java 21**<br>NeoForge `[21.1.248,21.2)`<br>*(tested `21.1.268`)* | **[Sophisticated Backpacks](https://www.curseforge.com/minecraft/mc-mods/sophisticated-backpacks)** `3.25.78`+ *(tested `1.21.1-3.26.27.2292`)*<br>**[Sophisticated Core](https://www.curseforge.com/minecraft/mc-mods/sophisticated-core)** `1.4.89`+ *(tested `1.21.1-1.5.52.2544`)* | **Option A (default):** **[Legendary Tabs](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs)** `1.21.1-2.0`+ *([file 8590971](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs/files/8590971))*<br>**Option B:** **[Mod Tabs](https://www.curseforge.com/minecraft/mc-mods/mod-tabs)** `1.21.1-2.7.0-Neoforge`+ *([file 9453812](https://www.curseforge.com/minecraft/mc-mods/mod-tabs/files/9453812))* + **[MidnightLib](https://modrinth.com/mod/midnightlib)** `1.10.1` | Safe dormant mode + one-time chat notice |
| **NeoForge 26.1.2**<br>`sophisticatedtab-26.1.2-0.8.5.jar` | **Java 25**<br>NeoForge `[26.1.2.76,26.2.0)`<br>*(tested `26.1.2.130`)* | **[Sophisticated Backpacks](https://www.curseforge.com/minecraft/mc-mods/sophisticated-backpacks)** `3.26.29`+ *(tested `26.1.2-3.26.29.2300`)*<br>**[Sophisticated Core](https://www.curseforge.com/minecraft/mc-mods/sophisticated-core)** `1.5.53`+ *(tested `26.1.2-1.5.53.2545`)* | **[Mod Tabs (Forked)](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked)** `26.1.2-0.2.0`+ *([file 8416705](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked/files/8416705))* + **[MidnightLib](https://modrinth.com/mod/midnightlib/version/1.9.3+26.1-neoforge)** `1.9.3+26.1-neoforge` *(Legendary Tabs has no 26.1.2 release)* | Safe dormant mode + one-time chat notice |

---

## Per-File Upload Requirement Notes

- **Forge 1.20.1 file (`sophisticatedtab-1.20.1-0.8.5.jar`):** Requires Minecraft `1.20.1`, Forge `47.x` (Java 17), `sophisticatedbackpacks` `3.20.0`+, `sophisticatedcore` `1.2.0`+, and **either** `legendarytabs` `1.20.1-2.0`+ **or** `modtabs` `1.20.1-2.7.0-Forge`+ (with `midnightlib` `1.9.2`). Client-only.
- **NeoForge 1.21.1 file (`sophisticatedtab-1.21.1-0.8.5.jar`):** Requires Minecraft `1.21.1`, NeoForge `21.1.248`+ (Java 21), `sophisticatedbackpacks` `3.25.78`+, `sophisticatedcore` `1.4.89`+, and **either** `legendarytabs` `1.21.1-2.0`+ **or** `modtabs` `1.21.1-2.7.0-Neoforge`+ (with `midnightlib` `1.10.1`). Client-only.
- **NeoForge 26.1.2 file (`sophisticatedtab-26.1.2-0.8.5.jar`):** Requires Minecraft `26.1.2`, NeoForge `26.1.2.76`+ (Java 25), `sophisticatedbackpacks` `3.26.29`+, `sophisticatedcore` `1.5.53`+, and **[Mod Tabs (Forked)](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked)** `26.1.2-0.2.0`+ ([file 8416705](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked/files/8416705)) with **MidnightLib** `1.9.3+26.1-neoforge`. Do not install 1.20.1/1.21.1 host jars. Client-only.

---

## Clean Install & Dedicated Server Notes

1. Place the matching `sophisticatedtab-<mc>-0.8.5.jar`, `sophisticatedcore`, `sophisticatedbackpacks`, and **one** supported tab host for your Minecraft version (plus `midnightlib` when using Mod Tabs / Mod Tabs Forked) into your client's `mods/` folder.
2. **Dedicated servers:** Do **not** need Sophisticated Tab, Legendary Tabs, or Mod Tabs—only Sophisticated Core and Sophisticated Backpacks are needed on multiplayer servers. If Sophisticated Tab is left in a dedicated server's `mods/` folder, it loads harmlessly as a no-op.
3. **Hid the gear tab?** Open **Mods → Sophisticated Tab → Config**, bind **Open Tab Settings** or **Show/Hide Settings Tab** under **Options → Controls → Key Binds → Sophisticated Tab** (both work while menus are open), or set `"settingsTabHidden": false` in `config/sophisticatedtab/tab_preferences.json`.
