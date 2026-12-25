# Configuration and Preferences

> **Note:** **This mod adds no commands.** All configuration and layout controls use client-side files, JVM startup properties, keybinds, or the in-game Settings screen.

Because Sophisticated Tab is strictly client-side, settings live inside each client instance's `config/` folder rather than per-world `serverconfig/`.

| Artifact | Location | Applies to | Reload / flush timing |
|---|---|---|---|
| **Preferences store** (`0.8.2+` schema v3; `1.21.1-0.8.0` schema v2) | `config/sophisticatedtab/tab_preferences.json` | Global chrome flags + per-(world/server × player) tab order & hidden backpacks | Loaded on client setup; debounced (`20` ticks = 1 s) and flushed on world logout / shutdown |
| **Client config TOML** (`1.21.1-0.8.0` standalone port only) | `config/sophisticatedtab-client.toml` | Chrome tab toggles, tab cap, drag toggle | Editable via **Mods → Sophisticated Tab → Config**; saved immediately on toggle |
| **Host override JVM flag** (`0.8.2+` only) | `-Dsophisticatedtab.host=modtabs` | Chooses Mod Tabs when both Legendary Tabs and Mod Tabs are installed | Read once during `FMLClientSetupEvent` |

> [!NOTE]
> **About `defaultconfigs/`:** Forge and NeoForge's `defaultconfigs/` directory only populates `SERVER` configs when new worlds are created. Sophisticated Tab registers **no** server config (`ModConfig.Type.SERVER`). To ship default client preferences in a modpack, place your starter files directly inside the pack's `config/` directory (`config/sophisticatedtab/tab_preferences.json`, or `config/sophisticatedtab-client.toml` for `1.21.1-0.8.0`).

---

## Preferences file (`config/sophisticatedtab/tab_preferences.json`)

Used across `1.20.1-0.8.5` (Forge), `1.21.1-0.8.5` (NeoForge), and `26.1.2-0.8.5` (NeoForge) with schema **v3** (also accessible in-game via **Mods → Sophisticated Tab → Config**).

### Root JSON keys (Schema v3)

| Key | Type | Default | Range / Values | Effect |
|---|---|---|---|---|
| `version` | integer | `3` | Integer (`1`, `2`, `3`) | Schema version written by `PreferencesCodec`. Files with `version > 3` load **read-only** so a newer build's fields are never overwritten on downgrade. |
| `settingsTabHidden` | boolean | `false` | `true` / `false` | Global flag hiding the gear Settings tab across all worlds and servers. Toggled by right-clicking the gear tab or pressing **Show/Hide Settings Tab**. |
| `layoutMode` | string | `"ADAPTIVE"` | `"ADAPTIVE"`, `"COMPACT"`, `"INDIVIDUAL"` | Normalized and preserved in schema v3 (`TabLayoutMode`). *(In `0.8.2+`, this field is persisted in JSON by `PreferencesCodec` and `PreferenceState`, with no in-game toggle or layout override wired yet.)* |
| `maxBackpackTabs` | integer | `0` | `0`–`36` (`0` = show all) | User cap on backpack tabs shown on the strip (`PreferenceState.MAX_BACKPACK_TAB_POOL = 36`). Editable live in Settings (`Max Tabs`) and enforced by `BackpackCatalogService.visible` / `CatalogOrdering.applyTabCap`. |
| `profiles` | object | `{}` | Map of `<scopeKey>` → profile | Active schema-v3 per-(world/server × player) profiles, sorted alphabetically on save. Empty profiles are omitted automatically. |
| `legacyProfiles` | object | *(omitted if empty)* | Map of older scope keys → profile | Preserved v1 (`legacy/...`) and v2 (`v2:sp/...`, `v2:mp/...`) entries kept intact so old data is never lost. |

### Per-profile keys (`profiles.<scopeKey>`)

Each key under `profiles` identifies one **world or server × player UUID** pair (`ScopeKey`):

- **Singleplayer (including Open to LAN):** `v3:sp:<base64url(level-folder)>:<player-uuid>`
  Keyed by the save's **folder name** (via `LevelResource.ROOT`), so renaming a world's display name keeps its layout, and deleting + recreating a world with the same display name does **not** leak stale backpack UUIDs.
- **Multiplayer / LAN / Realms:** `v3:mp:<base64url(normalized-address)>:<player-uuid>`
  Address normalization (`ServerAddresses.normalize`) lowercases hostnames, strips default port `:25565`, and brackets IPv6 literals. DNS aliases (e.g., domain vs IP) remain separate profiles.
- **Unknown scope (`unknown` / `v2:unknown` / `v3:unknown`):** Ephemeral sentinel before world load; reads empty, ignores writes, and is stripped on load.

| Key | Type | Default | Range / Cap | Effect |
|---|---|---|---|---|
| `label` | string | *(omitted if empty)* | Non-authoritative hint | Human-readable `sp/<folder>` or `mp/<address>` note written for inspection; ignored when matching scopes. |
| `orderedBackpacks` | string array | `[]` | Valid UUIDs, max `4096` entries | Explicit tab order (most-preferred first). Ranked backpacks sort first, unranked identified backpacks follow in discovery order, and UUID-less/ambiguous bags sort last. |
| `hiddenBackpacks` | string array | `[]` | Valid UUIDs, max `4096` entries | Backpacks hidden from the tab bar for this scope. Still carried in inventory and openable via Sophisticated Backpacks' `B` keybind or unhidden in Settings. |

### Reliability, migration, and recovery

- **Atomic writes & background I/O:** Writes serialize on the client thread from an immutable `PreferenceState` snapshot, then perform any one-time migration backup (`tab_preferences.json.bak.pre-v3`), write to `tab_preferences.json.tmp.<pid>`, and atomically replace the target on a daemon IO thread (`sophisticatedtab-prefs-io`). Stale `.tmp.*` files older than 1 hour are cleaned up automatically.
- **Debouncing & retries:** `PreferenceSaveScheduler` waits `20` quiet ticks (1 second) before writing asynchronously. Failed writes retain pending changes in memory, retry with exponential backoff (`40` to `6000` ticks), and report sustained failure once after `5` consecutive errors. Logout and JVM shutdown force a bounded (`2000 ms`) synchronous flush.
- **Lazy v2 → v3 migration:** When entering a world/server whose `v3:` profile does not exist yet, `PreferenceRepository` checks `legacyProfiles` for the matching `v2:` key, carries it forward once, and creates a one-time `tab_preferences.json.bak.pre-v3` backup before rewriting.
- **Corruption quarantine:** Malformed JSON or a non-object root triggers quarantine to `tab_preferences.json.broken.<ISO-timestamp>` and starts a clean session instead of silently overwriting broken data.

---

## Standalone 1.21.1-0.8.0 client TOML (`config/sophisticatedtab-client.toml`)

Only present in the earlier standalone `1.21.1-0.8.0` NeoForge port (`SophisticatedTabConfig`). Editable in-game via **Mods → Sophisticated Tab → Config**.

### `[tabs]`

| Option | Type | Default | Range | Effect |
|---|---|---|---|---|
| `tabs.showSettingsTab` | boolean | `true` | `true` / `false` | Show the gear tab that opens `BackpackSettingsScreen`. |
| `tabs.showBackToInventoryTab` | boolean | `true` | `true` / `false` | Show the Return-to-Inventory tab on backpack screens. |
| `tabs.maxBackpackTabs` | integer | `0` | `0`–`64` | Maximum backpack tabs contributed (`0` = unlimited). Excess tabs drop from the end of your order while remaining accessible via hotkeys. |

### `[interaction]`

| Option | Type | Default | Range | Effect |
|---|---|---|---|---|
| `interaction.enableDragReorder` | boolean | `true` | `true` / `false` | Enable click-and-drag along the tab bar to reorder backpack tabs. Disabling lets Mod Tabs handle native long-press-to-edit on backpack tabs. |

> **Schema v2 differences in `1.21.1-0.8.0`:** Its `tab_preferences.json` uses `version: 2` with `v2:sp/<sanitized-folder>/<uuid>` and `v2:mp/<sanitized-address>/<uuid>` keys, stores global chrome toggles in `sophisticatedtab-client.toml` rather than JSON, and adds an optional per-profile `hotkeySlots` object (`"1"`–`"8"` → backpack UUID) for **Open Backpack 1–8** pins.
