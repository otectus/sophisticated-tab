package dev.otectus.sophisticatedtab.client.compat.modtabs;

import dev.otectus.sophisticatedtab.client.host.HostKind;
import dev.otectus.sophisticatedtab.client.host.HostManager;
import dev.otectus.sophisticatedtab.client.host.TabHostBridge;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import vodmordia.modtabs.api.tabs_menu.TabsMenu;

/** Isolated entrypoint for Mod Tabs integration on Forge 1.20.1. */
public final class ModTabsHost {

    private ModTabsHost() {}

    public static void install(FMLClientSetupEvent event) {
        HostManager.setActiveHost(HostKind.MOD_TABS, new TabHostBridge() {
            @Override
            public void requestRefresh() {
                ModTabsRowRefresher.requestRefresh();
            }

            @Override
            public boolean isEditing(Screen screen) {
                return TabsMenu.isEditing(screen);
            }

            @Override
            public void onReturnToInventory() {
                TabsMenu.clearTabScreenTracking();
            }
        });
        event.enqueueWork(ModTabsCompat::register);
        MinecraftForge.EVENT_BUS.register(ModTabsSuppressor.class);
        MinecraftForge.EVENT_BUS.register(ModTabsInteractionHandler.class);
        MinecraftForge.EVENT_BUS.register(ModTabsRowRefresher.class);
    }
}
