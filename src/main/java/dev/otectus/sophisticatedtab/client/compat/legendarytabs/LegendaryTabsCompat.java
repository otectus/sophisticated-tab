package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import sfiomn.legendarytabs.api.tabs_menu.TabsMenu;

public final class LegendaryTabsCompat {
    // Pre-register a 36-slot pool (priorities 20..55, well below SettingsTab at
    // 100). Disabled slots collapse out of LegendaryTabs' layout with zero visual
    // overhead when carrying fewer bags, while >8 bags paginate cleanly via LT's
    // NextTabsButton.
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
