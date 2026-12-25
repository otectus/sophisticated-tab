package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sfiomn.legendarytabs.api.tabs_menu.TabsMenu;

public final class TabRowRefresher {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab");

    private static int lastSignature;
    private static boolean primed;
    private static boolean forceRefresh;
    private static boolean warned = false;

    private TabRowRefresher() {}

    public static void requestRefresh() {
        forceRefresh = true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        primed = false;
        if (TabsMenu.getScreenInfo(TabsMenu.resolveScreenIdentity(event.getScreen())) == null) {
            return;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        try {
            lastSignature = BackpackCatalogService.stripSignature(player);
            primed = true;
            forceRefresh = false;
        } catch (RuntimeException | LinkageError e) {
            warnOnce(e);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        try {
            tick();
        } catch (RuntimeException | LinkageError e) {
            warnOnce(e);
        }
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.screen;
        Player player = mc.player;
        if (screen == null || player == null) {
            return;
        }
        if (screen instanceof BackpackScreen) {
            return;
        }
        if (screen instanceof AbstractContainerScreen<?> container
                && !container.getMenu().getCarried().isEmpty()) {
            return;
        }
        if (LegendaryTabsInteractionHandler.gestureActive()) {
            return;
        }

        Class<?> screenClass = TabsMenu.resolveScreenIdentity(screen);
        if (TabsMenu.getScreenInfo(screenClass) == null) {
            return;
        }

        int signature = BackpackCatalogService.stripSignature(player);
        if (!primed) {
            lastSignature = signature;
            primed = true;
            return;
        }
        if (!forceRefresh && signature == lastSignature) {
            return;
        }

        lastSignature = signature;
        forceRefresh = false;
        screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    private static void warnOnce(Throwable e) {
        if (warned) {
            return;
        }
        warned = true;
        LOG.warn(
                "Could not refresh the LegendaryTabs row (internals changed?) - {}: {}",
                e.getClass().getSimpleName(),
                e.getMessage());
    }
}
