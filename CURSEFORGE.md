# Sophisticated Tab 0.8.5 for Minecraft 1.21.1 NeoForge

**One-click navigation tabs for every carried Sophisticated Backpack — supporting both Legendary Tabs and Mod Tabs with live `ItemStack` icons, Ender-linked endpoint support, duplicate-tab fixes across Accessories/Curios bridges, and over-8 pagination.**

## What's in 0.8.5

- **Dual optional tab hosts** — Integrates with **[Legendary Tabs](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs)** (`1.21.1-2.0`+, [file 8590971](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs/files/8590971)) **or** **[Mod Tabs](https://www.curseforge.com/minecraft/mc-mods/mod-tabs)** (`1.21.1-2.7.0-Neoforge`+, [file 9453812](https://www.curseforge.com/minecraft/mc-mods/mod-tabs/files/9453812) with **MidnightLib** `1.10.1`). If both are present, Legendary Tabs is chosen by default unless `-Dsophisticatedtab.host=modtabs` is set; if neither is installed, Sophisticated Tab stays dormant and shows a one-time chat reminder.
- **One physical backpack, one tab (Issue #1 & Ender Linker verified)** — Equipped bags viewed simultaneously through **Accessories** (`1.1.0-beta.54` + `accessories_compat_layer` `0.1.13`) and **Curios** (`9.6.1`) collapse cleanly into 1 tab, while separate identical bags, multiple unopened `*` UUID-less bags, and **Ender-linked** carriers sharing one contents UUID remain individually selectable with accurate shared-group capacity (`StorageLayoutMath.resolveLinkedLayout`) and exact active-endpoint highlighting.
- **Safe opens, Settings recovery & >8 pagination** — Pre-validates targets before tearing down menus, preserves 2×2 crafting inputs and cursor stacks without mouse recentering, supports up to **36** Legendary Tabs backpack slots and paginated/rotated/RTL Mod Tabs bars, and adds **Mods → Sophisticated Tab → Config** plus live in-screen **Open Tab Settings** / **Show/Hide Settings Tab** keybinds for instant recovery if the gear tab is hidden.

## Requirements (NeoForge 1.21.1)

- **Minecraft `1.21.1`**, **Java 21**, **NeoForge `21.1.248`+** (`[21.1.248,21.2)`, tested `21.1.268`)
- **Required:** **Sophisticated Backpacks `3.25.78`+** (tested `1.21.1-3.26.27.2292`) + **Sophisticated Core `1.4.89`+** (tested `1.21.1-1.5.52.2544`)
- **Install ONE tab host (optional at load time, client-only):**
  - **Legendary Tabs `1.21.1-2.0`+** ([file 8590971](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs/files/8590971))
  - **OR Mod Tabs `1.21.1-2.7.0-Neoforge`+** ([file 9453812](https://www.curseforge.com/minecraft/mc-mods/mod-tabs/files/9453812)) + **MidnightLib `1.10.1`**

**Client-only addon:** Dedicated servers do not need Sophisticated Tab, and the jar loads safely as a no-op if left on a dedicated server.
