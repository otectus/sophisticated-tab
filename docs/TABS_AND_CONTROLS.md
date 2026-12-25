# Tabs, Controls, and Settings

This guide covers every player-facing feature of Sophisticated Tab: how backpacks are discovered and rendered, how container switching avoids cursor warping and crafting-grid ghosts, and how reordering, hiding, and Settings work.

## How backpack tabs work

### Live icons and active highlight

- **One tab per physical backpack:** Each carried top-level Sophisticated Backpack receives its own tab displaying a defensive copy of its live `ItemStack`—preserving backpack tier (leather, copper, iron, gold, diamond, netherite), primary/accent dye colors, and custom anvil names.
- **Active tab state:** While viewing a carried `BackpackScreen`, the tab matching that exact backpack (`BackpackCatalogService.isEntryActive`) stays in its active/pressed state.
  - Sophisticated Tab matches by the open container's physical `(handlerName, identifier, slot)` route first, and falls back to `contentsUuid` only for non-linked bags.
  - Because matching checks `BackpackContextAccess.isTopLevelCarriedItemContext`, opening a **placed backpack block** in the world or a **nested sub-backpack** inside another backpack does **not** falsely highlight a carried tab.
- **Return to Inventory tab:** On Legendary Tabs (`0.8.2+`), `BackToInventoryTab` (`sophisticatedtab_back_to_inventory`, priority `10`) sits on `BackpackScreen` and uses Legendary Tabs' `inventory.png` icon while suppressing LT's built-in `InventoryTab` on that screen so there is no duplicate button. On `1.21.1-0.8.0` (`Mod Tabs`), a custom `BackToInventoryTab` with a crafting-table overlay serves the same purpose.

### Tab strip placement, capacity, and pagination (>8 bags)

- **Legendary Tabs (`0.8.2+`):**
  - Pre-registers **36** backpack tab slots (`sophisticatedtab_backpack_0` through `sophisticatedtab_backpack_35`, shared priority bucket `20`), with `BackToInventoryTab` at priority `10` and `SettingsTab` at priority `100`.
  - Unused slots collapse with zero visual footprint.
  - `TabScreenAttacher` attaches backpack and Settings tabs to **every** screen where Legendary Tabs already draws a tab bar (such as `InventoryScreen`, `BackpackScreen`, Curios screens, or Legendary Survival Overhaul screens) without adding bars to unregistered screens like chests.
  - When carrying more tabs than fit the screen width (e.g., >8 backpacks), Legendary Tabs automatically paginates the overflow behind its **Next Page** arrow button (`NextTabsButton`).
  - `SophisticatedBackpacksSizing` computes `BackpackScreen` width and height using the currently open backpack's `StorageLayout` (falling back to the first visible bag), matching Sophisticated Core's 9-column (`<= 81` slots) vs 12-column layout and scrollbar width.
- **Mod Tabs (`0.8.2+`):**
  - `ModTabsBackpackProvider` implements Mod Tabs' `DynamicTabProvider` (`contribute(Player, Screen, List<TabBase>)`), emitting one `ModTabsBackpackTab` per visible backpack plus `ModTabsSettingsTab` on every screen where Mod Tabs builds a tab bar—no fixed tab pool limit.
  - Mod Tabs handles pagination and tab bar sizing/headroom natively.
- **Standalone `1.21.1-0.8.0` (`Mod Tabs`):**
  - `BackpackTabProvider` contributes dynamic `BackpackTab` instances specifically on `InventoryScreen` and `BackpackScreen`, with optional `tabs.maxBackpackTabs` capping in `sophisticatedtab-client.toml`.

### Live row refresh

If you pick up, equip, unequip, dye, or rename a backpack while your inventory or another tabbed screen is open, `TabRowRefresher` (Legendary Tabs) / `ModTabsRowRefresher` (Mod Tabs) checks a cheap per-tick strip signature (`BackpackCatalogService.stripSignature`). When your carried backpacks or preferences change, it safely refreshes the screen via `Screen.resize(...)` instead of `Minecraft.setScreen(...)`—preserving container state and skipping `BackpackScreen` (so search text and upgrade tabs aren't reset) as well as any active cursor stack or drag gesture.

## Discovery, deduplication, and linked backpacks

Sophisticated Tab scans carried bags through Sophisticated Backpacks' own `PlayerInventoryProvider` (`BackpackInventoryAccess`), so it automatically sees:

- Hotbar and main inventory slots
- Offhand and chest armor slots
- **Curios** slots (Forge `1.20.1` & NeoForge `1.21.1`)
- **Accessories** slots (NeoForge `1.21.1`)
- **Cosmetic Armor** (where supported by Sophisticated Backpacks' inventory handlers)

### Strictly read-only scanning (`*` UUID-less bags)

`BackpackDiscovery` reads `backpackItem.getNumberOfSlots()` (combined with saved `inventorySlots` NBT / `ModCoreDataComponents.NUMBER_OF_INVENTORY_SLOTS` when larger), `wrapper.getColumnsTaken()`, `wrapper.getContentsUuid()`, and `LinkedStorageAccess.readEndpointUuid(stack)` without calling mutating handlers like `getInventoryHandler()` or `getNumberOfSlotRows()`. Because Sophisticated Backpacks assigns a `contentsUuid` lazily the first time a backpack is opened:

- Newly crafted, never-opened backpacks still appear on the tab strip with their live icon and open normally.
- Multiple unopened identical bags stay separate (two tabs, not collapsed).
- Because they have no persistent UUID yet, they display a gold `*` in Settings and cannot be dragged, moved, or hidden until you open them once.

### Issue #1 duplicate fix (bridged accessory slots)

When **Accessories**, **Curios**, and a slot compatibility bridge (**Accessories Compatibility Layer** `accessories_compat_layer` / `cclayer`) are installed together, Sophisticated Backpacks' handlers can report the same physical backpack twice. `BackpackAliasDeduplicator` merges observations that share:

1. The exact same live `ItemStack` instance (`IdentityHashMap`),
2. The exact same `(handlerName, identifier, slot)` route, or
3. A verified `accessories` ↔ `curios` bridged slot mapping (matching normalized slot identifier, slot index, and identity/item signature) when a bridge mod is active.

Meanwhile, **genuinely separate identical bags** (e.g., one equipped in a back slot and another in your inventory) always remain distinct tabs and open their own separate containers.

### Linked backpacks

When Sophisticated Core's linked storage (`LinkedStorageStackData` / `LINKED_STORAGE_ENDPOINT`) links two physical backpack items to the same shared storage contents, both bags share one `contentsUuid`—but each stack has a distinct **endpoint UUID**. Sophisticated Tab keys preferences and active highlights on the endpoint UUID (`BackpackEntry.uuid()`), so:

- Both linked bags get their own tab.
- Hiding or reordering one linked bag does not hide or move the other.
- Opening one highlights only the endpoint you clicked.
- Secondary linked carriers (for example, a 27-slot Leather Backpack linked to a 54-slot Iron or 108-slot Diamond primary) automatically inherit the shared link group's capacity (`StorageLayoutMath.resolveLinkedLayout` via synced `ClientLinkedStorageContents` or carried primary-carrier layout) without mutating unopened stacks.

### Nested sub-backpacks

Only **top-level** carried backpacks get tabs. Backpacks stored inside another backpack (`BackpackContext.ItemSubBackpack`) are not enumerated.

## Safe container switching

Clicking a tab (or `Open Backpack` in the right-click menu) routes through `BackpackOpenCoordinator`:

1. **Click-time revalidation (`BackpackTargetResolver`):** Confirms the clicked bag still exists in your inventory—matching by `endpointUuid` first, then `(route + contentsUuid)`, then unique `contentsUuid` (following slot moves), or exact slot + signature match for UUID-less bags. If the backpack was dropped or moved into a chest while the screen was open, the click is canceled safely and the strip refreshes instead of opening the wrong bag.
2. **Crafting-grid & cursor cleanup without cursor recentering:** Before sending `BackpackOpenMessage` (`1.20.1`) or `BackpackOpenPayload` (`1.21.1`), `closeQuietly` checks whether you have items sitting in the 2×2 inventory crafting grid, on your cursor stack, or in another open container. If so, it sends `ServerboundContainerClosePacket` and tears down the client menu without calling `Minecraft.setScreen(null)`. That returns crafting-grid and cursor items server-side without triggering GLFW mouse cursor recentering (`MouseHandler.grabMouse()`).
3. **Standalone Settings transition (`0.8.3`+):** Opening `BackpackSettingsScreen` from an open container invokes `BackpackOpenCoordinator.prepareForStandaloneScreen()`, which runs the same quiet container close server-side without recentering the cursor before switching to the standalone Settings screen.

## Reordering and hiding tabs

### Drag-and-drop

Left-click and hold any identified backpack tab, then move the mouse horizontally (more than `4` pixels). A translucent ghost icon follows your cursor and a `2 px` white drop indicator shows where the tab will land. Release to save the new order.

- **Page-bounded & RTL drag (>8 bags):** When viewing page 2+ on a paginated strip, drag boundaries map strictly within the visible page slice (`OrderMath.visibleBoundaryForVisualPage`), including Mod Tabs' `TabOrder.RIGHT_TO_LEFT` layout.
- **Rotated / vertical bars & long-press edit mode:** `ModTabsInteractionHandler` projects cursor coordinates into unrotated bar space (`TabsMenu.inverseRotatePoint`), rotates the drop indicator and right-click context anchor to match `TabsMenu.currentEffectiveRotation()`, preserves Mod Tabs pagination via `TabsMenu.markScreenOpenedViaTab`, and honors Mod Tabs' 1500 ms stationary hold to enter bar edit mode (`TabsMenu.enterEditMode`).
- **Clicks:** Releasing while the cursor remains over the pressed tab (without dragging past `4` pixels) opens the backpack cleanly; moving off-tab cancels the click.
- **Layout editor protection:** On Mod Tabs, Sophisticated Tab stands down automatically whenever Mod Tabs' bar layout editor (`TabsMenu.isEditing(screen)`) is active.

### Right-click context menus

Right-clicking a tab opens a floating context menu (`AbstractTabContextMenu`):

![Right-click popup context menu on a backpack tab offering Hide Tab, Pin Left, and Move Left/Right](/screenshots/docs/sophisticated-tab/tab-right-click-context-menu.webp "Reorder, pin, or hide cluttered backpack tabs in one click from the context menu.")

| Tab right-clicked | Menu options | Notes |
|---|---|---|
| **Backpack tab** | `Open Backpack`, `Move Left`, `Move Right`, `Hide This Backpack` | `Move Left`/`Move Right` operate on the visible strip and disable at row ends. `Move`/`Hide` disable for `*` UUID-less or ambiguous bags. |
| **Settings (gear) tab** | `Hide Settings Tab` *(plus `Open Tab Settings` in `1.21.1-0.8.0`)* | Immediately removes the gear tab from the strip when hidden. |
| **Return to Inventory tab** *(1.21.1-0.8.0 only)* | `Hide This Tab` | Sets `tabs.showBackToInventoryTab = false` in `sophisticatedtab-client.toml`. |

Click anywhere outside the menu or press `Esc` to dismiss without changes.

### Settings screen (`BackpackSettingsScreen`)

Click the gear tab (or press the **Open Tab Settings** keybind) to open **Sophisticated Tab — Settings**, rendered in a texture-based vanilla GUI style (customizable by resource packs via `assets/sophisticatedtab/textures/gui/settings_screen.png` and `gui/theme.json`) while retaining the full **top navigation tab strip** (backpacks, Settings gear, and mirrored Inventory mod tabs in `0.8.3`+) so you can jump directly from Settings to any backpack or mod tab without closing the screen first:

![Open Backpack GUI displaying top-row tabs and tooltip for Tab Settings configuration](/screenshots/docs/sophisticated-tab/backpack-tab-settings-button.webp "Switch smoothly between carried bags without leaving your backpack screen.")

- **Top controls (`0.8.4+`):**
  - **Settings Tab: Shown / Hidden:** Toggles the gear tab on or off live without needing to edit JSON or bind a second key.
  - **Max Tabs (`-` / `All` or `1`–`36` / `+`):** Limits how many backpack tabs appear on the strip (`Shift`-click steps by 5; click the center label to toggle back to `All`). Overflow bags stay visible in Settings with a **Capped** pill and can be promoted into the active strip at any time.
- **Currently Carried:** Lists carried top-level backpacks in **live strip order** (visible tabs first, capped overflow next, then hidden bags) inside a scrollable recessed well with a slot-framed icon, name, interactive `12×15` scrollbar thumb, in-row **`▲`/`▼`** reorder buttons (`Shift`-click jumps to first/last, enabling instant cross-page reordering), and a green **Visible**, muted **Capped**, or red **Hidden** eye-icon pill. Click the row or pill to toggle visibility.
  - Rows marked with a gold **`*`** lack a persistent contents UUID (open the bag once to assign one) or are ambiguous duplicates.
  - *(In `1.21.1-0.8.0` only)*: Each row also includes a hotkey-slot badge (`-` or `#1`–`#8`) to pin a bag to **Open Backpack 1–8**, plus a **Tab Row** section at the top to toggle the Settings and Return-to-Inventory tabs.
- **Saved but not carried:** Lists backpack UUIDs remembered in your current world/server profile (for example, bags left in a chest) by their 8-character UUID prefix and a barrier placeholder icon.
- **Footer buttons:**
  - **Reset Order:** Clears your custom tab ordering for the current world/server profile (requires clicking again within 3 seconds while labeled **Confirm?**).
  - **Reset Hidden:** Unhides all hidden backpacks in the current profile (also uses the 3-second **Confirm?** check).
  - **Clean Unused:** Immediately removes saved preferences for backpacks you are not currently carrying.
  - **Done:** Saves/invalidates the catalog cache and returns to the parent screen.

## Keybinds and Settings tab recovery

Bind keys under **Options → Controls → Key Binds → Sophisticated Tab** (all unbound by default):

- **Open Tab Settings** (`key.sophisticatedtab.openSettings`): Opens `BackpackSettingsScreen` from normal gameplay **and** live while `InventoryScreen`, `BackpackScreen`, `BackpackSettingsScreen`, or other container screens are open (`0.8.5+`, ignoring focused text inputs and Mod Tabs edit mode; pressing it again inside Settings closes back to your return backpack or parent screen).
- **Show/Hide Settings Tab** (`key.sophisticatedtab.toggleSettingsTab`): Toggles whether the gear tab appears on the strip — works live both in gameplay and while `InventoryScreen`, `BackpackScreen`, `BackpackSettingsScreen`, or other container screens are open (ignoring focused text inputs and Mod Tabs edit mode).
- **Mods → Sophisticated Tab → Config** (`0.8.5+`): Opens `BackpackSettingsScreen` directly from the Forge/NeoForge Mods list, even when the gear tab is hidden and both keybinds are unbound.
- **Open Backpack 1–8** (`key.sophisticatedtab.openBackpack1`–`8`, `1.21.1-0.8.0` only): Opens the backpack pinned to that slot, or falls back to the bag at that position in your visible tab order. Pinned hotkeys still work even if you hide that bag's tab.

> [!TIP]
> **If you hid the Settings gear tab without binding a key:**
> - **In `0.8.5+`:** Click **Mods → Sophisticated Tab → Config** in-game, bind **Open Tab Settings** or **Show/Hide Settings Tab** in Controls, or set `"settingsTabHidden": false` in `config/sophisticatedtab/tab_preferences.json`.
> - **In `0.8.2`–`0.8.4`:** Open `config/sophisticatedtab/tab_preferences.json` and change `"settingsTabHidden": true` to `false` (or bind **Show/Hide Settings Tab** in Controls).
> - **In `1.21.1-0.8.0`:** Open **Mods → Sophisticated Tab → Config → Tabs** in-game and set **Show Settings Tab** back to `true`, or edit `config/sophisticatedtab-client.toml`.
