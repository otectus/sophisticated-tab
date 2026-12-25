package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import dev.otectus.sophisticatedtab.client.host.HostKind;
import dev.otectus.sophisticatedtab.client.host.HostManager;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Isolated entrypoint for Legendary Tabs integration on NeoForge 1.21.1. */
public final class LegendaryTabsHost {

    private LegendaryTabsHost() {}

    public static void install(FMLClientSetupEvent event) {
        HostManager.setActiveHost(HostKind.LEGENDARY_TABS, TabRowRefresher::requestRefresh);
        event.enqueueWork(LegendaryTabsCompat::register);
        NeoForge.EVENT_BUS.register(LegendaryTabsInteractionHandler.class);
        NeoForge.EVENT_BUS.register(TabScreenAttacher.class);
        NeoForge.EVENT_BUS.register(RedundantTabSuppressor.class);
        NeoForge.EVENT_BUS.register(TabRowRefresher.class);
    }
}
