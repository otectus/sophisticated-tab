# Getting Started

**Sophisticated Tab** adds one navigation tab for every **Sophisticated Backpack** you are carrying—across your hotbar, main inventory, offhand, chest armor slot, and equipped accessory slots (Curios / Accessories). Instead of a single generic backpack button, each tab renders that bag's real `ItemStack` icon (tier, dye colors, and custom name) and opens that exact backpack with one click.

Because Sophisticated Tab is **client-only**, dedicated servers do not need it installed. You only need **Sophisticated Backpacks** and **Sophisticated Core** on the server if you play multiplayer, and a supported tab host (**Legendary Tabs** or **Mod Tabs**) on your client.

## Supported versions and requirements

Sophisticated Tab supports Minecraft **1.20.1 (Forge)**, **1.21.1 (NeoForge)**, and **26.1.2 (NeoForge)** on the unified **`0.8.5`** release line. Install **Sophisticated Backpacks**, **Sophisticated Core**, and **one** supported tab host for your exact Minecraft version on the client:

### Release 0.8.5 — Version-Specific Dependency Contract Matrix

| Component | 1.20.1 Forge (`1.20.1-0.8.5`) | 1.21.1 NeoForge (`1.21.1-0.8.5`) | 26.1.2 NeoForge (`26.1.2-0.8.5`) | Side |
|---|---|---|---|---|
| **Minecraft** (`minecraft`) | `1.20.1` | `1.21.1` | `26.1.2` (`[26.1.2,26.2)`) | Client & Server |
| **Mod Loader** | Forge `[47,48)` (tested `47.4.32`) | NeoForge `[21.1.248,21.2)` (tested `21.1.268`) | NeoForge `[26.1.2.76,26.2.0)` (tested `26.1.2.130`) | Client & Server |
| **Java** | **Java 17** | **Java 21** | **Java 25** | Client & Server |
| **Sophisticated Tab** (`sophisticatedtab`) | `1.20.1-0.8.5` | `1.21.1-0.8.5` | `26.1.2-0.8.5` | **Client only** (safe if left on server) |
| **Sophisticated Backpacks** (`sophisticatedbackpacks`) | `3.20.0`+ (verified `3.26.27.2293`) | `3.25.78`+ (verified `1.21.1-3.26.27.2292`) | `3.26.29`+ (verified `26.1.2-3.26.29.2300`) | Client & Server |
| **Sophisticated Core** (`sophisticatedcore`) | `1.2.0`+ (verified `1.5.50.2543`) | `1.4.89`+ (verified `1.21.1-1.5.52.2544`) | `1.5.53`+ (verified `26.1.2-1.5.53.2545`) | Client & Server |
| **Tab Host — Option A: Legendary Tabs** (`legendarytabs`) | `1.20.1-2.0`+ ([`2.1` file 9918610](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs/files/9918610)) | `1.21.1-2.0`+ ([file 8590971](https://www.curseforge.com/minecraft/mc-mods/legendary-tabs/files/8590971)) | *Not available on 26.1.2* | **Client only** |
| **Tab Host — Option B: Mod Tabs / Mod Tabs (Forked)** (`modtabs`) + **MidnightLib** (`midnightlib`) | [Mod Tabs `1.20.1-2.7.0-Forge`](https://www.curseforge.com/minecraft/mc-mods/mod-tabs/files/9453810) + [MidnightLib `1.9.2`](https://www.curseforge.com/minecraft/mc-mods/midnightlib/files/7318663) | [Mod Tabs `1.21.1-2.7.0-Neoforge`](https://www.curseforge.com/minecraft/mc-mods/mod-tabs/files/9453812) + MidnightLib `1.10.1` | [Mod Tabs (Forked) `26.1.2-0.2.0`](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked/files/8416705) + [MidnightLib `1.9.3+26.1-neoforge`](https://modrinth.com/mod/midnightlib/version/1.9.3+26.1-neoforge) | **Client only** |

> **Important 26.1.2 Host Rules:** Do **not** install 1.20.1 or 1.21.1 host jars on 26.1.2, and never install both upstream *Mod Tabs* and *Mod Tabs (Forked)* together (both expose `modId="modtabs"`). For historical standalone `1.21.1-0.8.0` notes and staged `26.2` details, see [Compatibility & Port Notes](COMPATIBILITY.md#1211-and-26x-neoforge-port-notes).

## Choosing a tab host

At startup, Sophisticated Tab detects which tab host mod is present via `HostSelector`:

- **Only Legendary Tabs installed** → Uses Legendary Tabs (`LEGENDARY_TABS`).
- **Only Mod Tabs installed** → Uses Mod Tabs (`MOD_TABS`). *(Remember to also install **MidnightLib**, which Mod Tabs requires.)*
- **Both Legendary Tabs and Mod Tabs installed** → **Legendary Tabs** owns the backpack tabs by default and leaves Mod Tabs untouched. To force Mod Tabs instead, add the JVM argument:
  ```text
  -Dsophisticatedtab.host=modtabs
  ```
- **Neither host installed** → Sophisticated Tab stays safely dormant without crashing and prints a one-time chat reminder when you join a world:
  > `[Sophisticated Tab] No supported tab host mod (Legendary Tabs 2.0+ or Mod Tabs 2.7.0+) was detected. Install one tab host to enable backpack tabs.`

## Keybinds and controls

All keybinds are **unbound by default** so they never conflict with other mods. Configure them under **Options → Controls → Key Binds → Sophisticated Tab**.

| Control / Keybind | Default | Availability | Action |
|---|---|---|---|
| **Left-click backpack tab** | — | All versions | Opens that exact carried backpack |
| **Left-click-drag backpack tab** | — | All versions | Reorders the tab along the visible row/page |
| **Right-click backpack tab** | — | All versions | Opens context menu (`Open Backpack`, `Move Left`, `Move Right`, `Hide This Backpack`) |
| **Click gear tab** | — | All versions | Opens the Sophisticated Tab Settings screen |
| **Right-click gear tab** | — | All versions | Opens context menu (`Hide Settings Tab`) |
| **Click Return to Inventory tab** | — | Legendary Tabs (`0.8.2+`) / `1.21.1-0.8.0` | Closes the backpack container cleanly and returns to your player inventory |
| **Open Tab Settings** (`key.sophisticatedtab.openSettings`) | Unbound | All versions | Opens `BackpackSettingsScreen` from gameplay or live inside Inventory, Backpack, Settings, and container screens (`0.8.5+`; closes Settings back to its return bag/parent on a second press) |
| **Show/Hide Settings Tab** (`key.sophisticatedtab.toggleSettingsTab`) | Unbound | All versions | Toggles whether the gear Settings tab is visible on the tab strip (works live in gameplay and inside open menus) |
| **Mods → Sophisticated Tab → Config** | Built-in button | `0.8.5+` | Opens `BackpackSettingsScreen` directly from the Forge/NeoForge Mods screen—even if the gear tab is hidden and both keybinds are unbound |
| **Open Backpack 1–8** (`key.sophisticatedtab.openBackpack1`–`8`) | Unbound | `1.21.1-0.8.0` only | Opens the backpack pinned to slot 1–8 (or at that tab row position if unpinned) |

## First 10 minutes

![Top row of inventory tabs showing carried Sophisticated Backpacks beside a Settings gear tab](/screenshots/docs/sophisticated-tab/inventory-backpack-tabs-bar.webp "Open any carried backpack or Curios pack from clickable header tabs right inside your inventory.")

1. **Install the required jars.** Place `sophisticatedcore`, `sophisticatedbackpacks`, `sophisticatedtab`, and either `legendarytabs` or `modtabs` + `midnightlib` into your client's `mods/` folder.
2. **Craft or equip a backpack.** Put one or more Sophisticated Backpacks in your hotbar, main inventory, offhand, chest armor slot, or an equipped Curios/Accessories back slot.
3. **Open your inventory (`E`).** A tab for each carried backpack appears along the tab bar alongside a gear **Tab Settings** button. Dyed, renamed, and upgraded backpacks show their exact item appearance.
4. **Click a tab to open it.** The tab bar switches to the backpack screen, highlights the tab belonging to the bag you have open, and adds a **Return to Inventory** tab (on Legendary Tabs) so you can jump back to your inventory or directly into another carried backpack.
5. **Open a brand-new backpack once.** Freshly crafted backpacks do not have a Sophisticated Backpacks contents UUID until opened for the first time. Until then, they show `*` in Settings and cannot be hidden or reordered. Open a fresh bag once and it becomes customizable immediately.
6. **Arrange your strip.** Drag tabs left or right along the row, or right-click any backpack tab to **Move Left**, **Move Right**, or **Hide This Backpack**. Hidden bags stay safely in your inventory and can still be opened via Sophisticated Backpacks' own `B` keybind or unhidden later from the gear **Settings** screen.
7. **Bind recovery keys if you hide the gear tab.** Before right-clicking the gear tab to hide it, bind **Open Tab Settings** or **Show/Hide Settings Tab** under **Options → Controls → Key Binds → Sophisticated Tab** so you can still access settings later.

For every mechanic in detail, continue to [Tabs, Controls, and Settings](TABS_AND_CONTROLS.md).
