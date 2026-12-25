package dev.otectus.sophisticatedtab.client.compat.modtabs;

import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import vodmordia.modtabs.api.tabs_menu.TabsMenu;
import vodmordia.modtabs.config.Config;

public final class ModTabsCompat {

    private ModTabsCompat() {}

    public static void register() {
        Config.Baked.sophisticatedBackpacksTabEnabled = false;
        TabsMenu.registerScreenWithAllTabs(
                BackpackSettingsScreen.class,
                BackpackSettingsScreen::tabHostWidth,
                BackpackSettingsScreen::tabHostHeight);
        TabsMenu.finalizePendingRegistrations();
        TabsMenu.registerDynamicProvider(new ModTabsBackpackProvider());
    }
}
