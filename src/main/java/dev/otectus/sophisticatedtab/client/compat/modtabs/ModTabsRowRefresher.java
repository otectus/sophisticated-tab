package dev.otectus.sophisticatedtab.client.compat.modtabs;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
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
import vodmordia.modtabs.api.tabs_menu.TabsMenu;
import vodmordia.modtabs.client.screens.NextTabsButton;
import vodmordia.modtabs.client.screens.TabButton;

/**
 * Refreshes Mod Tabs rows safely via {@link Screen#resize} when the carried
 * backpack strip changes mid-screen. Never calls {@code TabsMenu.reinitCurrentScreen()}
 * because that invokes {@code Minecraft.setScreen}, which fires {@code menu.removed(player)}.
 */
public final class ModTabsRowRefresher {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/modtabs");

    private static int lastSignature;
    private static boolean primed;
    private static boolean forceRefresh;
    private static boolean recoveringStalePage;
    private static boolean warned;

    private ModTabsRowRefresher() {}

    public static void requestRefresh() {
        forceRefresh = true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        primed = false;
        BackpackOpenCoordinator.normalizeInventoryMenuIfStale();
        Screen screen = event.getScreen();
        if (screen == null || !TabsMenu.hasTabsForScreen(screen)) {
            return;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        try {
            if (!recoveringStalePage && shouldResetStalePage(screen)) {
                TabsMenu.clearTabScreenTracking();
                recoveringStalePage = true;
                try {
                    Minecraft mc = Minecraft.getInstance();
                    screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                } finally {
                    recoveringStalePage = false;
                }
                return;
            }
            lastSignature = BackpackCatalogService.stripSignature(player);
            primed = true;
            forceRefresh = false;
        } catch (RuntimeException | LinkageError e) {
            warnOnce(e);
        }
    }

    /**
     * Guards against Mod Tabs keeping a stale {@code preservedStartTabIndex} after the
     * enabled tab count shrinks below a single page or below the preserved offset.
     */
    private static boolean shouldResetStalePage(Screen screen) {
        if (!TabsMenu.wasScreenOpenedViaTab()) {
            return false;
        }
        int enabledCount = TabsMenu.getEnabledTabs().size();
        if (enabledCount <= 0) {
            return false;
        }
        int renderedCount = 0;
        boolean hasNextButton = false;
        for (GuiEventListener child : screen.children()) {
            if (child instanceof TabButton) {
                renderedCount++;
            } else if (child instanceof NextTabsButton) {
                hasNextButton = true;
            }
        }
        return renderedCount == 0 || (!hasNextButton && renderedCount < enabledCount);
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
        if (screen instanceof BackpackScreen || TabsMenu.isEditing(screen)) {
            return;
        }
        if (screen instanceof AbstractContainerScreen<?> container
                && !container.getMenu().getCarried().isEmpty()) {
            return;
        }
        if (ModTabsInteractionHandler.gestureActive()) {
            return;
        }
        if (!TabsMenu.hasTabsForScreen(screen)) {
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
        LOG.warn("Could not refresh Mod Tabs row: {}", e.toString());
    }
}
