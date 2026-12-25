package dev.otectus.sophisticatedtab.client.compat.modtabs;

import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vodmordia.modtabs.api.tabs_menu.TabDisplayMode;
import vodmordia.modtabs.api.tabs_menu.TabsMenu;
import vodmordia.modtabs.config.Config;

public final class ModTabsSuppressor {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/modtabs");
    private static boolean warned;

    private ModTabsSuppressor() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenInitPre(ScreenEvent.Init.Pre event) {
        try {
            Config.Baked.sophisticatedBackpacksTabEnabled = false;
            if (event.getScreen() instanceof BackpackSettingsScreen
                    && !TabsMenu.hasTabsForScreen(BackpackSettingsScreen.class)) {
                TabsMenu.forceRegisterScreenWithAllTabs(
                        BackpackSettingsScreen.class,
                        BackpackSettingsScreen::tabHostWidth,
                        BackpackSettingsScreen::tabHostHeight,
                        TabDisplayMode.NORMAL);
                TabsMenu.finalizePendingRegistrations();
            }
        } catch (RuntimeException | LinkageError e) {
            if (!warned) {
                warned = true;
                LOG.warn("Could not suppress Mod Tabs built-in backpack tab: {}", e.toString());
            }
        }
    }
}
