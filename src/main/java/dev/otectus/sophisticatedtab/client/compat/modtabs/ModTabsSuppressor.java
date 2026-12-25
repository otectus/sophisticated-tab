package dev.otectus.sophisticatedtab.client.compat.modtabs;

import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vodmordia.modtabs.api.tabs_menu.TabDisplayMode;
import vodmordia.modtabs.api.tabs_menu.TabsMenu;
import vodmordia.modtabs.config.Config;

/**
 * Keeps Mod Tabs' built-in generic Sophisticated Backpacks tab disabled across
 * MidnightLib config reloads while preserving BackpackScreen registration and
 * {@code reserveTabBarHeadroom}, and ensures {@link BackpackSettingsScreen}
 * keeps the full Mod Tabs navigation strip.
 */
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
