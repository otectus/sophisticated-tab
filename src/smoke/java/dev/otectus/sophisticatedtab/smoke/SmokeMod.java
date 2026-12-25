package dev.otectus.sophisticatedtab.smoke;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.LoggerFactory;

@Mod("sophisticatedtab_smoke")
public final class SmokeMod {
    public SmokeMod() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientSmoke.register();
        } else {
            NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
                if (!ModList.get().isLoaded("sophisticatedtab")) {
                    throw new AssertionError("Release mod did not load on dedicated server");
                }
                LoggerFactory.getLogger("sophisticatedtab/smoke").info("SERVER_PARITY_SMOKE_PASS");
                event.getServer().halt(false);
            });
        }
    }
}
