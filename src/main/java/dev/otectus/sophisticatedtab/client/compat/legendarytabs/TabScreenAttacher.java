package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sfiomn.legendarytabs.api.tabs_menu.TabBase;
import sfiomn.legendarytabs.api.tabs_menu.TabsMenu;

// Puts our backpack tabs on every screen LegendaryTabs draws a tab row on,
// rather than only the two we can name at compile time.
//
// BackpackTab and SettingsTab declare InventoryScreen and BackpackScreen in
// initTabOnScreens() because those are the only screen classes we can import.
// But LegendaryTabs registers a row on far more than that - Curios'
// CuriosScreenV2, LegendarySurvivalOverhaul's BodyHealthScreen, and any screen
// a data-driven tab seeds - and on those our tabs were absent, leaving
// LegendaryTabs' own generic backpack button as the only way in. Its icon is a
// single anonymous backpack, so on exactly the screens where our per-backpack
// tabs would help most, the user got the least specific thing available.
//
// LegendaryTabs solves the same problem for its own inventory tab with
// TabsMenu.fanOutInventoryTab(), and Runic Skills does it for its Skills tab in
// LegendaryTabsClientIntegration. This is that pattern.
public final class TabScreenAttacher {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab");

    private static boolean warned = false;

    private TabScreenAttacher() {}

    // Init.Pre, ahead of LegendaryTabs' Init.Post listener that builds the
    // TabButton widgets, so a tab attached here is picked up on the same frame
    // the screen opens. HIGHEST additionally puts this before
    // RedundantTabSuppressor's Init.Post pass, which needs to see the tabs we
    // just added in order to decide that LegendaryTabs' generic tab is now
    // redundant on this screen.
    //
    // Per screen init rather than once at setup: TabRegistry.reloadTabs() seeds
    // new screen classes on world join and on every /reload, so the set of
    // screens worth attaching to is not known until each one actually opens.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenInitPre(ScreenEvent.Init.Pre event) {
        try {
            Class<?> screenClass = TabsMenu.resolveScreenIdentity(event.getScreen());
            if (screenClass == BackpackSettingsScreen.class) {
                TabsMenu.ensureScreenInfo(
                        BackpackSettingsScreen.class,
                        BackpackSettingsScreen::tabHostWidth,
                        BackpackSettingsScreen::tabHostHeight,
                        null,
                        0,
                        0);
                mirrorInventoryTabsToSettings();
            }
            attachTo(screenClass);
        } catch (RuntimeException | LinkageError e) {
            warnOnce(e);
        }
    }

    @SubscribeEvent
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        if (event.getScreen() instanceof BackpackSettingsScreen settingsScreen) {
            try {
                TabsMenu.updateButtonsPosition(settingsScreen, settingsScreen.panelLeft(), settingsScreen.panelTop());
            } catch (RuntimeException | LinkageError e) {
                warnOnce(e);
            }
        }
    }

    private static void mirrorInventoryTabsToSettings() {
        TabsMenu.ScreenInfo inventory = TabsMenu.getScreenInfo(InventoryScreen.class);
        if (inventory == null || inventory.tabs == null) {
            return;
        }
        Set<TabBase> existing = existingTabs(TabsMenu.getScreenInfo(BackpackSettingsScreen.class));
        for (Map.Entry<Integer, List<TabBase>> bucket : inventory.tabs.entrySet()) {
            int priority = bucket.getKey();
            for (TabBase tab : new ArrayList<>(bucket.getValue())) {
                if (tab instanceof BackToInventoryTab || tab instanceof BackpackTab || tab instanceof SettingsTab) {
                    continue;
                }
                if (existing.add(tab)) {
                    TabsMenu.addTabToScreen(
                            tab,
                            BackpackSettingsScreen.class,
                            BackpackSettingsScreen::tabHostWidth,
                            BackpackSettingsScreen::tabHostHeight,
                            priority);
                }
            }
        }
    }

    private static void attachTo(Class<?> screenClass) {
        // Read, never create. addTabToScreen routes through ensureScreenInfo,
        // a computeIfAbsent - calling it for a screen LegendaryTabs has not
        // registered would grow a tab row on a screen that is meant to have
        // none, every chest included.
        TabsMenu.ScreenInfo info = TabsMenu.getScreenInfo(screenClass);
        if (info == null) {
            return;
        }

        // Pre-check membership so repeat screen opens do not invoke
        // TabsMenu.addTabToScreen (which logs three INFO lines per call even
        // when the tab is already present).
        Set<TabBase> existing = existingTabs(info);
        for (BackpackTab tab : LegendaryTabsCompat.backpackTabs()) {
            if (existing.add(tab)) {
                TabsMenu.addTabToScreen(tab, screenClass, info.width, info.height, tab.priority());
            }
        }

        SettingsTab settings = LegendaryTabsCompat.settingsTab();
        if (settings != null && existing.add(settings)) {
            TabsMenu.addTabToScreen(settings, screenClass, info.width, info.height, SettingsTab.priority());
        }

        // BackToInventoryTab is deliberately not fanned out. It exists to leave
        // a backpack screen, and on any other screen it would duplicate
        // LegendaryTabs' own inventory tab, which we leave in place everywhere
        // except BackpackScreen.
    }

    private static Set<TabBase> existingTabs(TabsMenu.ScreenInfo info) {
        Set<TabBase> existing = Collections.newSetFromMap(new IdentityHashMap<>());
        if (info == null || info.tabs == null) {
            return existing;
        }
        for (List<TabBase> bucket : info.tabs.values()) {
            if (bucket != null) {
                existing.addAll(bucket);
            }
        }
        return existing;
    }

    private static void warnOnce(Throwable e) {
        if (warned) {
            return;
        }
        warned = true;
        LOG.warn(
                "Could not attach backpack tabs to a LegendaryTabs screen (internals changed?) - {}: {}",
                e.getClass().getSimpleName(),
                e.getMessage());
    }
}
