# Sophisticated Tab 0.8.5 — NeoForge 26.1.2 (Java 25)

Adds per-backpack navigation tabs for **Sophisticated Backpacks** to **[Mod Tabs (Forked)](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked)** on Minecraft `26.1.2` (NeoForge, Java 25), showing each carried backpack's live `ItemStack` icon, active highlight, and one-click access to that exact physical bag or Ender-linked carrier.

## Highlights in 26.1.2-0.8.5

- **Modernized `0.8.5` parity on Java 25 & Mod Tabs (Forked) `0.2.0`+.** Upgrades the initial `26.1.2-0.6.0` port to the shared `0.8.5` client architecture (`BackpackAliasDeduplicator`, `LinkedStorageAccess`, `StorageLayoutMath`, `BackpackTargetResolver`, `BackpackOpenCoordinator`, `HostSelector`, `GuiTheme`, and schema-v3 `tab_preferences.json`).
- **One physical backpack, one tab.** Deduplicates bridged accessory views of one physical bag without mutating unopened DataComponents, while preserving separate tabs for distinct identical bags, multiple `*` unopened bags, and Ender-linked shared-storage carriers (propagating shared primary-carrier capacity across linked endpoints).
- **Textured Settings GUI, persistent top tabs & recovery paths.** Standalone 9-slice `BackpackSettingsScreen` and stratum-layered `AbstractTabContextMenu` (`GuiGraphicsExtractor` + `settings_screen.png` and resource-pack-layerable `gui/theme.json`), `▲`/`▼` reorder controls (`Shift`-click jumps to start/end), `Max Tabs` (`All` or `1`–`36`), `Settings Tab: Shown/Hidden`, **Mods → Sophisticated Tab → Config** button recovery, and live in-screen `Open Tab Settings` / `Show/Hide Settings Tab` keybinds.
- **In-place 26.1.2 screen refresh & optional-host dormant mode.** `ModTabsRowRefresher` rebuilds open screen widgets via `Screen#rebuildWidgets()` without stacking duplicate widgets or invoking `Screen#removed()`, and `modtabs` is optional at load time so missing-host setups remain safely dormant with a one-time chat reminder.

## Requirements

| Component | Mod ID | Minimum floor | Pinned build/test version | Side |
| --- | --- | --- | --- | --- |
| Minecraft | `minecraft` | `26.1.2` (`[26.1.2,26.2)`) | `26.1.2` | Client & Server |
| Java | — | **Java 25** (full JDK for builds) | Eclipse Adoptium `25` | Client & Server |
| NeoForge | `neoforge` | `26.1.2.76` (`[26.1.2.76,26.2.0)`) | `26.1.2.130` | Client & Server |
| Sophisticated Backpacks | `sophisticatedbackpacks` | `3.26.29` | `26.1.2-3.26.29.2300` (`JqsmnYth`) | Client & Server |
| Sophisticated Core | `sophisticatedcore` | `1.5.53` | `26.1.2-1.5.53.2545` (`12p16NkI`) | Client & Server |
| Mod Tabs (Forked) *(optional host)* | `modtabs` | `26.1.2-0.2.0` | `26.1.2-0.2.0` ([CF file 8416705](https://www.curseforge.com/minecraft/mc-mods/mod-tabs-forked/files/8416705)) | **Client only** |
| MidnightLib *(required by Mod Tabs Forked)* | `midnightlib` | `1.7.5` | `1.9.3+26.1-neoforge` | **Client only** |

> **Important:** Do **not** install 1.20.1 or 1.21.1 tab-host jars on 26.1.2, and never install both upstream *Mod Tabs* and *Mod Tabs (Forked)* together (both declare `modId="modtabs"`).

## Build and verify (requires JDK 25)

```bash
export JAVA_HOME=/path/to/jdk-25
./gradlew build
./gradlew runServerSmoke -Psophisticatedtab.serverIsolation=true -Psophisticatedtab.packagedJar=true
./gradlew runClientSmoke -Psophisticatedtab.smokeProfile=neo2612-085-mt
./gradlew runClientSmoke -Psophisticatedtab.smokeProfile=neo2612-085-none -Psophisticatedtab.host=none
```

Build outputs:
- `build/libs/sophisticatedtab-26.1.2-0.8.5.jar`
- `build/libs/sophisticatedtab-26.1.2-0.8.5-sources.jar`

## License

MIT — includes MIT attribution for Legendary Tabs icon conventions in `META-INF/LEGENDARYTABS-LICENSE`. Upstream classes are never bundled.
