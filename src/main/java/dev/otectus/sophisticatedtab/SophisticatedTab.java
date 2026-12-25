package dev.otectus.sophisticatedtab;

import dev.otectus.sophisticatedtab.client.ClientBootstrap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(SophisticatedTab.MOD_ID)
public final class SophisticatedTab {
    public static final String MOD_ID = "sophisticatedtab";

    public SophisticatedTab(IEventBus modBus, ModContainer container) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientBootstrap.registerModEvents(modBus, container);
        }
    }
}
