package dev.otectus.sophisticatedtab.client.compat.modtabs;

import java.util.List;

import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.catalog.BackpackEntry;
import dev.otectus.sophisticatedtab.client.prefs.BackpackTabPreferences;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import vodmordia.modtabs.api.tabs_menu.DynamicTabProvider;
import vodmordia.modtabs.api.tabs_menu.TabBase;

/**
 * Contributes one tab per visible carried backpack plus the Settings gear tab
 * on every screen where Mod Tabs builds a tab bar.
 */
public final class ModTabsBackpackProvider implements DynamicTabProvider {

    @Override
    public void contribute(Player player, Screen screen, List<TabBase> out) {
        if (player == null) {
            return;
        }
        List<BackpackEntry> visible = BackpackCatalogService.visible(player);
        for (int i = 0; i < visible.size(); i++) {
            out.add(new ModTabsBackpackTab(visible.get(i), i));
        }
        if (!BackpackTabPreferences.isSettingsTabHidden()) {
            out.add(new ModTabsSettingsTab());
        }
    }
}
