# Pack Authors

This guide covers everything modpack authors and resource-pack creators need to customize or bundle Sophisticated Tab.

## Modpack integration

1. **Client-side only:** Include `sophisticatedtab` in client pack exports. Dedicated server packs do not need it (though leaving the jar on a server is harmless).
2. **Choose your tab host:** Include **either** `legendarytabs` (`2.0`+) **or** `modtabs` (`2.7.0`+ plus `midnightlib`) in your pack's `mods/`.
   - If your pack ships both hosts and you want **Mod Tabs** to own the backpack strip instead of Legendary Tabs, add `-Dsophisticatedtab.host=modtabs` to your recommended launcher JVM flags.
3. **Pre-seeding client config/preferences:** Because Sophisticated Tab has no server-synced `ModConfig.Type.SERVER`, place default config files directly in your pack's `config/` folder (not `defaultconfigs/`):
   - **`0.8.2+` (1.20.1 & 1.21.1):** `config/sophisticatedtab/tab_preferences.json` (useful if you want `"settingsTabHidden": true` by default).
   - **`1.21.1-0.8.0` standalone port:** `config/sophisticatedtab-client.toml` (for `maxBackpackTabs`, `showSettingsTab`, `showBackToInventoryTab`, `enableDragReorder`).

## Datapack notes

Sophisticated Tab ships **zero datapack files**—no custom recipes, tags, advancements, loot tables, or dimension/worldgen JSONs. Even suppressing Legendary Tabs' bundled `data/legendarytabs/tabs/sophisticated_backpacks.json` is handled client-side in `RedundantTabSuppressor` so your server never needs a custom datapack override for client UI behavior.

## Resource pack customization

Resource packs can customize Sophisticated Tab's Settings & context menu GUI atlas (`settings_screen.png`) and layered theme (`gui/theme.json`), tab icons, language strings, or (`1.21.1-0.8.0` only) legacy custom tab chrome.

| Resource | Path | `pack_format` | Notes |
|---|---|---|---|
| **Settings gear icon** | `assets/sophisticatedtab/textures/gui/settings.png` | `15` (1.20.1) / `34` (1.21.1) / `[84, 0]` (26.1.2+) | Must be **18×18** PNG. Legendary Tabs' `TabBase.render` hard-codes `18, 18` source dimensions; any other size will smear UVs across the icon slot. |
| **Settings & context menu GUI atlas** | `assets/sophisticatedtab/textures/gui/settings_screen.png` | `15` (1.20.1) / `34` (1.21.1) / `[84, 0]` (26.1.2+) | *(0.8.3+)* **256×256** texture atlas for `BackpackSettingsScreen` and `AbstractTabContextMenu` (panel, context popup, recessed list well, slots, section headers, row states, visibility toggle pills, scrollbar track/thumb, and eye icons). Packs can re-texture this file directly without writing JSON, or pair it with `gui/theme.json` for custom UVs, nine-slice borders, text colors, and shadow flags. |
| **GUI theme definition** | `assets/sophisticatedtab/gui/theme.json` | `15` (1.20.1) / `34` (1.21.1) / `[84, 0]` (26.1.2+) | *(0.8.3+)* Layered JSON theme evaluated across the active resource-pack stack (`GuiThemeLoader`), supporting per-sprite `texture`, `texture_size`, `uv`, `border` (single int or `[l,t,r,b]`), `tile`, `remove`, semantic `colors` (`title`, `section_header`, `row_text`, `row_text_hidden`, `row_text_unknown`, `empty_text`, `toggle_visible_text`, `toggle_hidden_text`, `badge_muted_text`, `uuid_text`), `title_shadow` / `row_text_shadow`, and optional `conditions` (`packs_enabled`, `mods_loaded`). |
| **Blank item underlay** | `assets/sophisticatedtab/textures/gui/blank_icon.png` | `15` (1.20.1) / `34` (1.21.1) / `[84, 0]` (26.1.2+) | **18×18** transparent PNG returned by Legendary Tabs `BackpackTab.getIconTexture()`. Keep transparent unless intentionally adding a backdrop beneath backpack items. |
| **Legacy 1.21.1-0.8.0 chrome** | `assets/sophisticatedtab/textures/gui/backpack_tab.png` | `34` (1.21.1-0.8.0 only) | **52×22** atlas (`U=0` normal, `U=26` hover/active). Removed in `0.8.2+`; override `legendarytabs:textures/gui/buttons.png` for `0.8.2+` Legendary Tabs chrome instead. |
| **Return to Inventory icon** | `legendarytabs:textures/gui/inventory.png` | `15` / `34` | `0.8.2+` `BackToInventoryTab` reuses Legendary Tabs' own `inventory.png` 18×18 icon. |
| **Language strings** | `assets/sophisticatedtab/lang/en_us.json` | `15` / `34` | Customize tooltips, context menu labels, Settings GUI labels, keybind names, or missing-host notice. |

> Backpack item icons themselves are rendered through vanilla `GuiGraphics.renderItem`, so any resource pack changing **Sophisticated Backpacks** item textures, models, or dye tints applies to the tabs automatically.

---

## Copy-pasteable examples

### Custom `assets/sophisticatedtab/gui/theme.json` sprites & theme layer (`0.8.3`+)

`GuiThemeLoader` merges every `sophisticatedtab:gui/theme.json` layer from bottom to top over the built-in vanilla fallback. Sprites (`panel`, `context_panel`, `well`, `slot`, `section_header`, `row`, `row_hover`, `row_muted`, `row_muted_hover`, `toggle_visible`, `toggle_visible_hover`, `toggle_hidden`, `toggle_hidden_hover`, `toggle_disabled`, `scroll_track`, `scroller`, `scroller_hover`, `scroller_disabled`, `eye_visible`, `eye_hidden`) resolve aliases automatically if a pack omits specialized states (for example, `context_panel -> panel`, `row_hover -> row`).

```json
{
  "texture": "sophisticatedtab:textures/gui/settings_screen.png",
  "texture_size": [256, 256],
  "title_shadow": true,
  "row_text_shadow": true,
  "colors": {
    "title": "#FFD8AA",
    "section_header": "#E6CFA6",
    "toggle_visible_text": "#C6FFD0",
    "toggle_hidden_text": "#FFC6C6"
  }
}
```

> Tip: Pack-specific overrides inside a dedicated resource pack should omit `conditions` so enabling or disabling that resource pack automatically switches the theme layer on or off on resource reload.

### Resource pack `pack.mcmeta`

Use `"pack_format": 15` for Minecraft `1.20.1`, `"pack_format": 34` for Minecraft `1.21.1`, or `"min_format": [84, 0]` / `"max_format": [99, 0]` for Minecraft `26.1.2`+:

```json
{
  "pack": {
    "pack_format": 15,
    "description": "Custom Sophisticated Tab icons and labels"
  }
}
```

### Language override (`assets/sophisticatedtab/lang/en_us.json`)

```json
{
  "tooltip.sophisticatedtab.tab.inventory": "Return to Inventory",
  "tooltip.sophisticatedtab.tab.backpack_empty": "No backpack",
  "tooltip.sophisticatedtab.tab.settings": "Tab Settings",
  "gui.sophisticatedtab.context.title": "Backpack Tab",
  "gui.sophisticatedtab.context.open": "Open Backpack",
  "gui.sophisticatedtab.context.moveLeft": "Move Left",
  "gui.sophisticatedtab.context.moveRight": "Move Right",
  "gui.sophisticatedtab.context.hide": "Hide This Backpack",
  "gui.sophisticatedtab.context.hideSettings": "Hide Settings Tab",
  "gui.sophisticatedtab.settings.title": "Sophisticated Tab — Settings",
  "key.categories.sophisticatedtab": "Sophisticated Tab",
  "key.sophisticatedtab.openSettings": "Open Tab Settings",
  "key.sophisticatedtab.toggleSettingsTab": "Show/Hide Settings Tab",
  "message.sophisticatedtab.missing_host": "[Sophisticated Tab] No supported tab host mod (Legendary Tabs 2.0+ or Mod Tabs 2.7.0+) was detected. Install one tab host to enable backpack tabs."
}
```

### Pre-seeded preferences (`config/sophisticatedtab/tab_preferences.json`, schema v3)

Ship a minimal global baseline (for example, hiding the gear tab by default while leaving `profiles` empty so players keep clean per-world profiles):

```json
{
  "version": 3,
  "settingsTabHidden": false,
  "layoutMode": "ADAPTIVE",
  "maxBackpackTabs": 0,
  "profiles": {}
}
```

### Standalone `1.21.1-0.8.0` client config (`config/sophisticatedtab-client.toml`)

```toml
#Which Sophisticated Tab entries appear in the Mod Tabs row.
[tabs]
	#Show the gear tab that opens the Sophisticated Tab settings screen.
	showSettingsTab = true
	#Show the 'Return to Inventory' tab on backpack screens.
	showBackToInventoryTab = true
	#Maximum number of backpack tabs to contribute to the row (0 = unlimited, range 0 ~ 64).
	maxBackpackTabs = 4

#Mouse and keyboard behaviour on the tab row.
[interaction]
	#Allow click-and-drag along the tab row to reorder backpack tabs.
	enableDragReorder = true
```

## World upgrades and safe removal

- **Adding to an existing pack/world:** Safe at any time. Nothing is written to world saves, chunks, or backpack NBT/DataComponents during scanning.
- **Upgrading from `0.8.0`–`0.8.2` to `0.8.3`:** Existing schema-v3 `tab_preferences.json` profiles load directly. Older `v2:` profiles in `legacyProfiles` migrate lazily per world/server on join after creating a one-time `tab_preferences.json.bak.pre-v3` backup.
- **Removing Sophisticated Tab:** Completely safe mid-world. Because Sophisticated Tab registers zero blocks, items, entities, recipes, or world data, removing the jar leaves worlds and backpacks intact. (You may optionally delete `config/sophisticatedtab/` and `config/sophisticatedtab-client.toml` if unused.)
