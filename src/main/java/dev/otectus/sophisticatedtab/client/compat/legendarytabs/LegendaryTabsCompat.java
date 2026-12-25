package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import sfiomn.legendarytabs.api.tabs_menu.TabsMenu;

public final class LegendaryTabsCompat {
    public static final int BACKPACK_TAB_POOL = 36;

    private static List<BackpackTab> BACKPACK_TABS = Collections.emptyList();
    private static SettingsTab SETTINGS_TAB;

    private LegendaryTabsCompat() {}

    public static void register() {
        TabsMenu.ensureScreenInfo(
                BackpackSettingsScreen.class,
                BackpackSettingsScreen::tabHostWidth,
                BackpackSettingsScreen::tabHostHeight,
                null,
                0,
                0);
        TabsMenu.register(new BackToInventoryTab());

        ArrayList<BackpackTab> tabs = new ArrayList<>(BACKPACK_TAB_POOL);
        for (int i = 0; i < BACKPACK_TAB_POOL; i++) {
            BackpackTab tab = new BackpackTab(i);
            TabsMenu.register(tab);
            tabs.add(tab);
        }
        BACKPACK_TABS = Collections.unmodifiableList(tabs);

        SETTINGS_TAB = new SettingsTab();
        TabsMenu.register(SETTINGS_TAB);
    }

    public static SettingsTab settingsTab() {
        return SETTINGS_TAB;
    }

    public static List<BackpackTab> backpackTabs() {
        return BACKPACK_TABS;
    }
}
