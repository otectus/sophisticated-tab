package dev.otectus.sophisticatedtab.client.compat.modtabs;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vodmordia.modtabs.api.tabs_menu.TabsMenu;
import vodmordia.modtabs.client.screens.NextTabsButton;
import vodmordia.modtabs.client.screens.TabButton;

public final class ModTabsRowRefresher {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/modtabs");

    private static int lastSignature;
    private static boolean primed;
    private static boolean forceRefresh;
    private static boolean recoveringStalePage;
    private static boolean warned;
    private static java.lang.reflect.Method rebuildWidgetsMethod;
    private static boolean rebuildWidgetsFailed;

    private ModTabsRowRefresher() {}

    public static void requestRefresh() {
        forceRefresh = true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        primed = false;
        BackpackOpenCoordinator.normalizeInventoryMenuIfStale();
        Screen screen = event.getScreen();
        if (screen == null || !TabsMenu.hasTabsForScreen(screen.getClass())) {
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
                    rebuildScreenInPlace(screen);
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

    private static boolean shouldResetStalePage(Screen screen) {
        if (!TabsMenu.wasScreenOpenedViaTab()) {
            return false;
        }
        var enabled = TabsMenu.getEnabledTabs();
        int enabledCount = enabled == null ? 0 : enabled.size();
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
    public static void onClientTick(ClientTickEvent.Post event) {
        try {
            tick();
        } catch (RuntimeException | LinkageError e) {
            warnOnce(e);
        }
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.gui.screen();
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
        if (!TabsMenu.hasTabsForScreen(screen.getClass())) {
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
        rebuildScreenInPlace(screen);
    }

    /**
     * Rebuilds {@code screen}'s widget list in place via {@code Screen#rebuildWidgets()} (which calls
     * {@code clearWidgets()}, {@code init()}, and fires {@code ScreenEvent.Init.Pre}/{@code Post})
     * without invoking {@code Screen#removed()} or leaving prior widgets stacked in {@code children()}.
     */
    public static void rebuildScreenInPlace(Screen screen) {
        if (screen == null) {
            return;
        }
        if (!rebuildWidgetsFailed) {
            try {
                if (rebuildWidgetsMethod == null) {
                    java.lang.reflect.Method m = Screen.class.getDeclaredMethod("rebuildWidgets");
                    m.setAccessible(true);
                    rebuildWidgetsMethod = m;
                }
                rebuildWidgetsMethod.invoke(screen);
                return;
            } catch (ReflectiveOperationException e) {
                rebuildWidgetsFailed = true;
            }
        }
        TabsMenu.reinitCurrentScreen();
    }

    private static void warnOnce(Throwable e) {
        if (warned) {
            return;
        }
        warned = true;
        LOG.warn("Could not refresh Mod Tabs row: {}", e.toString());
    }
}
