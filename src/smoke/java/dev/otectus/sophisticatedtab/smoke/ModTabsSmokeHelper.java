package dev.otectus.sophisticatedtab.smoke;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.compat.modtabs.ModTabsBackpackTab;
import dev.otectus.sophisticatedtab.client.compat.modtabs.ModTabsInteractionHandler;
import dev.otectus.sophisticatedtab.client.compat.modtabs.ModTabsSettingsTab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import vodmordia.modtabs.api.tabs_menu.TabsMenu;
import vodmordia.modtabs.client.screens.NextTabsButton;
import vodmordia.modtabs.client.screens.TabButton;

/** Host-isolated smoke helpers for Mod Tabs on 1.21.1 NeoForge. */
final class ModTabsSmokeHelper {

    private ModTabsSmokeHelper() {}

    static List<TabButton> backpackButtons(Screen screen) {
        return screen.children().stream()
                .filter(c -> c instanceof TabButton b && b.tabBase instanceof ModTabsBackpackTab)
                .map(c -> (TabButton) c)
                .sorted(Comparator.comparingInt(TabButton::getX))
                .toList();
    }

    static int countBackpackButtons(Screen screen) {
        return (int) screen.children().stream()
                .filter(c -> c instanceof TabButton b && b.tabBase instanceof ModTabsBackpackTab)
                .count();
    }

    static boolean hasNativeDuplicate(Screen screen) {
        return screen.children().stream()
                .anyMatch(c -> c instanceof TabButton b
                        && b.tabBase.getClass().getName().contains("SophisticatedBackpacks"));
    }

    static boolean hasSettingsTab(Screen screen) {
        return screen.children().stream()
                .anyMatch(c -> c instanceof TabButton b && b.tabBase instanceof ModTabsSettingsTab);
    }

    static boolean hasAnyTabButton(Screen screen) {
        return screen.children().stream().anyMatch(c -> c instanceof TabButton);
    }

    static boolean hasNextPageButton(Screen screen) {
        return screen.children().stream().anyMatch(c -> c instanceof NextTabsButton);
    }

    static void ensureMaxTabsPerPageForTest(Minecraft mc, int maxPerPage) {
        TabsMenu.setMaxTabsPerPage(maxPerPage);
        if (mc.screen != null) {
            mc.screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        }
    }

    static void nextPage(Screen screen) {
        TabsMenu.nextTabButtons(screen);
    }

    static void openBackpackTab(Player player, int index) {
        var visible = BackpackCatalogService.visible(player);
        BackpackOpenCoordinator.openBackpack(visible.get(index));
    }

    static boolean isBackpackTabActive(Screen screen, Player player, int index) {
        var visible = BackpackCatalogService.visible(player);
        return index < visible.size() && BackpackCatalogService.isEntryActive(visible.get(index), screen, player);
    }

    static void openSettings(Player player) {
        new ModTabsSettingsTab().openTargetScreen(player);
    }

    static void rightClickFirstBackpackTab(Screen screen) {
        TabButton button = backpackButtons(screen).getFirst();
        int clickX = button.getX() + TabsMenu.getAnimatedXOffset() + Math.max(2, TabsMenu.tabWidth(button.isFeatured()) / 2);
        int clickY = button.getY() + TabsMenu.getAnimatedYOffset() + Math.max(2, TabsMenu.tabHeight(button.isFeatured()) / 2);
        NeoForge.EVENT_BUS.post(
                new ScreenEvent.MouseButtonPressed.Pre(screen, clickX, clickY, 1));
    }

    static int firstVisibleBackpackIndex(Screen screen) {
        var buttons = backpackButtons(screen);
        return buttons.isEmpty() ? -1 : ((ModTabsBackpackTab) buttons.getFirst().tabBase).visualIndex();
    }

    static void clickFirstVisibleBackpackTab(Minecraft mc) {
        TabButton button = backpackButtons(mc.screen).getFirst();
        int clickX = button.getX() + TabsMenu.getAnimatedXOffset() + Math.max(2, TabsMenu.tabWidth(button.isFeatured()) / 2);
        int clickY = button.getY() + TabsMenu.getAnimatedYOffset() + Math.max(2, TabsMenu.tabHeight(button.isFeatured()) / 2);
        var press = new ScreenEvent.MouseButtonPressed.Pre(mc.screen, clickX, clickY, 0);
        NeoForge.EVENT_BUS.post(press);
        ClientSmoke.require(press.isCanceled() && ModTabsInteractionHandler.gestureActive(),
                "Mod Tabs click press captured");
        var release = new ScreenEvent.MouseButtonReleased.Pre(mc.screen, clickX, clickY, 0);
        NeoForge.EVENT_BUS.post(release);
        ClientSmoke.require(release.isCanceled() && !ModTabsInteractionHandler.gestureActive(),
                "Mod Tabs click release triggers open");
    }

    static void registerSecondaryScreen(Class<? extends Screen> cls) {
        TabsMenu.registerScreenWithAllTabs(cls, p -> 176, p -> 166);
        TabsMenu.finalizePendingRegistrations();
    }

    static void dragFirstBeyondLast(Minecraft mc, boolean expectLastGlobal) {
        ClientSmoke.require(!TabsMenu.isEditing(mc.screen), "Mod Tabs not in edit mode");
        var buttons = backpackButtons(mc.screen);
        var first = buttons.getFirst();
        var last = buttons.getLast();
        int movingVisualIndex = ((ModTabsBackpackTab) first.tabBase).visualIndex();
        var visibleBefore = BackpackCatalogService.visible(mc.player);
        UUID moving = visibleBefore.get(movingVisualIndex).uuid().orElseThrow();

        int ax = TabsMenu.getAnimatedXOffset();
        int ay = TabsMenu.getAnimatedYOffset();
        int startX = first.getX() + ax + Math.max(2, TabsMenu.tabWidth(first.isFeatured()) / 2);
        int y = first.getY() + ay + Math.max(2, TabsMenu.tabHeight(first.isFeatured()) / 2);
        int x = last.getX() + ax + TabsMenu.tabWidth(last.isFeatured()) + 2;
        var press = new ScreenEvent.MouseButtonPressed.Pre(mc.screen, startX, y, 0);
        NeoForge.EVENT_BUS.post(press);
        ClientSmoke.require(press.isCanceled() && ModTabsInteractionHandler.gestureActive(),
                "Mod Tabs drag press captured");
        GuiGraphics gui = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        ModTabsInteractionHandler.onRenderPost(new ScreenEvent.Render.Post(mc.screen, gui, x, y, 0));
        gui.flush();
        NeoForge.EVENT_BUS.post(new ScreenEvent.MouseButtonReleased.Pre(mc.screen, x, y, 0));
        ClientSmoke.require(!ModTabsInteractionHandler.gestureActive(),
                "Mod Tabs drag release clears gesture");

        var visibleAfter = BackpackCatalogService.visible(mc.player);
        if (expectLastGlobal) {
            ClientSmoke.require(
                    visibleAfter.getLast().uuid().orElseThrow().equals(moving),
                    "Mod Tabs mouse drag commits rightmost drop");
        } else {
            int lastVisibleIdx = ((ModTabsBackpackTab) last.tabBase).visualIndex();
            ClientSmoke.require(
                    visibleAfter.get(lastVisibleIdx).uuid().orElseThrow().equals(moving),
                    "Mod Tabs page-2 mouse drag stays bounded to current page");
        }
    }
}
