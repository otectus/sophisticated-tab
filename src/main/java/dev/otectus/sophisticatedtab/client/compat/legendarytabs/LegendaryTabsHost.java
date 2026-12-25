package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import dev.otectus.sophisticatedtab.client.host.HostKind;
import dev.otectus.sophisticatedtab.client.host.HostManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Isolated entrypoint for Legendary Tabs integration on Forge 1.20.1. */
public final class LegendaryTabsHost {

    private LegendaryTabsHost() {}

    public static void install(FMLClientSetupEvent event) {
        HostManager.setActiveHost(HostKind.LEGENDARY_TABS, TabRowRefresher::requestRefresh);
        event.enqueueWork(LegendaryTabsCompat::register);
        MinecraftForge.EVENT_BUS.register(LegendaryTabsInteractionHandler.class);
        MinecraftForge.EVENT_BUS.register(TabScreenAttacher.class);
        MinecraftForge.EVENT_BUS.register(RedundantTabSuppressor.class);
        MinecraftForge.EVENT_BUS.register(TabRowRefresher.class);
    }
}
