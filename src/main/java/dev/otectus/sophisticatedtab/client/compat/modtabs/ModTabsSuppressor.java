package dev.otectus.sophisticatedtab.client.compat.modtabs;

import dev.otectus.sophisticatedtab.client.compat.legendarytabs.SophisticatedBackpacksSizing;
import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vodmordia.modtabs.api.tabs_menu.TabDisplayMode;
import vodmordia.modtabs.api.tabs_menu.TabsMenu;

public final class ModTabsSuppressor {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/modtabs");
    private static boolean warned;

    private ModTabsSuppressor() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenInitPre(ScreenEvent.Init.Pre event) {
        try {
            boolean dirty = false;
            if (event.getScreen() instanceof BackpackScreen
                    && !TabsMenu.hasTabsForScreen(BackpackScreen.class)) {
                TabsMenu.forceRegisterScreenWithAllTabs(
                        BackpackScreen.class,
                        SophisticatedBackpacksSizing::getWidth,
                        SophisticatedBackpacksSizing::getHeight,
                        TabDisplayMode.NORMAL);
                dirty = true;
            }
            if (event.getScreen() instanceof BackpackSettingsScreen
                    && !TabsMenu.hasTabsForScreen(BackpackSettingsScreen.class)) {
                TabsMenu.forceRegisterScreenWithAllTabs(
                        BackpackSettingsScreen.class,
                        BackpackSettingsScreen::tabHostWidth,
                        BackpackSettingsScreen::tabHostHeight,
                        TabDisplayMode.NORMAL);
                dirty = true;
            }
            if (dirty) {
                TabsMenu.finalizePendingRegistrations();
            }
        } catch (RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                LOG.warn("Could not ensure Mod Tabs screen registration: {}", e.toString());
            }
        }
    }

    @SubscribeEvent
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        if (event.getScreen() instanceof BackpackSettingsScreen settingsScreen) {
            TabsMenu.updateButtonsPosition(
                    settingsScreen,
                    settingsScreen.panelLeft(),
                    settingsScreen.panelTop());
        }
    }
}
