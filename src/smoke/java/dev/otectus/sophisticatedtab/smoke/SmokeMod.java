package dev.otectus.sophisticatedtab.smoke;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import org.slf4j.LoggerFactory;

@Mod("sophisticatedtab_smoke")
public final class SmokeMod {
    public SmokeMod() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientSmoke.register();
        } else {
            MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
                if (!ModList.get().isLoaded("sophisticatedtab")) {
                    throw new AssertionError("Release mod did not load on dedicated server");
                }
                LoggerFactory.getLogger("sophisticatedtab/smoke").info("SERVER_PARITY_SMOKE_PASS");
                event.getServer().halt(false);
            });
        }
    }
}
