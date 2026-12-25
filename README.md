# Sophisticated Tab 0.8.5 — NeoForge 26.2 (Java 25, Staged Release)

> **Publication Gate:** As of December 25, 2026, no public `26.2` tab-host release has been published yet on CurseForge or Modrinth. This target has been built and verified against an isolated LGPL-2.1 `26.2` port of **[Mod Tabs (Forked)](https://github.com/otectus/mod-tabs)** (`modtabs-26.2-0.3.0.jar`). **Publish `modtabs-26.2-0.3.0.jar` to CurseForge project `1593940` first, set `modtabs_curse_file=<published_file_id>` in `gradle.properties`, and re-run `./gradlew build` before publishing `sophisticatedtab-26.2-0.8.5.jar` or advertising 26.2 on CurseForge.**

## Verified 26.2 Stack

| Component | Mod ID | Minimum floor | Verified build/test version | Side |
| --- | --- | --- | --- | --- |
| Minecraft | `minecraft` | `26.2` (`[26.2,26.3)`) | `26.2` | Client & Server |
| Java | — | **Java 25** | Eclipse Adoptium `25` | Client & Server |
| NeoForge | `neoforge` | `26.2.0` (`[26.2.0,26.3.0)`) | `26.2.0.95` | Client & Server |
| Sophisticated Backpacks | `sophisticatedbackpacks` | `3.26.28` | `26.2-3.26.28.2301` (Modrinth `6rLQjwp6`) | Client & Server |
| Sophisticated Core | `sophisticatedcore` | `1.5.51` | `26.2-1.5.51.2546` (Modrinth `McCIC4Vz`) | Client & Server |
| Mod Tabs (Forked) *(staged optional host)* | `modtabs` | `26.2-0.3.0` | `26.2-0.3.0` (LGPL-2.1 fork port) | **Client only** |
| MidnightLib *(required by Mod Tabs Forked)* | `midnightlib` | `1.7.5` | `1.10.1+26.2-neoforge` (Modrinth `zLCs1BY8`) | **Client only** |
| Curios API *(optional accessory compat)* | `curios` | — | `16.0.1+26.2` (Modrinth `ocDAvbe8`) | Client & Server |

## Minecraft 26.2 API Adaptations

- `Minecraft#screen` / `Minecraft#setScreen(...)` migrated to `Minecraft.getInstance().gui.screen()` / `Minecraft.getInstance().gui.setScreen(...)` (`Gui` reorganization in 26.2).
- Shares the complete `0.8.5` catalog, physical alias deduplication, Ender-linked shared-group capacity propagation, `Screen#rebuildWidgets()` in-place row refresher, 9-slice `GuiGraphicsExtractor` Settings & context menu theme, **Mods → Sophisticated Tab → Config** factory, live in-screen keybinds, and schema-v3 preferences with `26.1.2-0.8.5`.
- `verifyJarContents` enforces that zero `vodmordia.*`, `sfiomn.*`, `net.p3pp3rf1y.*`, or smoke test classes are packaged inside `sophisticatedtab-26.2-0.8.5.jar`.
