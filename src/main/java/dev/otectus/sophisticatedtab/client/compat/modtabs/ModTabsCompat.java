package dev.otectus.sophisticatedtab.client.compat.modtabs;

import dev.otectus.sophisticatedtab.client.compat.legendarytabs.SophisticatedBackpacksSizing;
import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import vodmordia.modtabs.api.tabs_menu.TabsMenu;

/**
 * Registers both {@link BackpackScreen} and {@link BackpackSettingsScreen} with
 * Mod Tabs (Forked) 0.2.0+, which deliberately strips built-in third-party screen
 * integrations from its minimal core.
 */
public final class ModTabsCompat {

    private ModTabsCompat() {}

    public static void register() {
        TabsMenu.registerScreenWithAllTabs(
                BackpackScreen.class,
                SophisticatedBackpacksSizing::getWidth,
                SophisticatedBackpacksSizing::getHeight);
        TabsMenu.registerScreenWithAllTabs(
                BackpackSettingsScreen.class,
                BackpackSettingsScreen::tabHostWidth,
                BackpackSettingsScreen::tabHostHeight);
        TabsMenu.finalizePendingRegistrations();
        TabsMenu.registerDynamicProvider(new ModTabsBackpackProvider());
    }
}
