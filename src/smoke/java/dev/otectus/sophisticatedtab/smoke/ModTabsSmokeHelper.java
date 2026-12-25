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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import vodmordia.modtabs.api.tabs_menu.TabsMenu;
import vodmordia.modtabs.client.screens.NextTabsButton;
import vodmordia.modtabs.client.screens.TabButton;

/** Host-isolated smoke helpers for Mod Tabs (Forked) 0.2.0+ on NeoForge 26.1.2. */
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
        long count = screen.children().stream()
                .filter(c -> c instanceof TabButton b && b.tabBase instanceof ModTabsSettingsTab)
                .count();
        if (count > 1) {
            throw new AssertionError("Duplicate ModTabsSettingsTab widgets stacked on screen: " + count);
        }
        return count == 1;
    }

    static boolean hasAnyTabButton(Screen screen) {
        return screen.children().stream().anyMatch(c -> c instanceof TabButton);
    }

    static boolean hasNextPageButton(Screen screen) {
        return screen.children().stream().anyMatch(c -> c instanceof NextTabsButton);
    }

    static void ensureMaxTabsPerPageForTest(Minecraft mc, int maxPerPage) {
        TabsMenu.setMaxTabsPerPage(maxPerPage);
        if (mc.gui.screen() != null) {
            dev.otectus.sophisticatedtab.client.compat.modtabs.ModTabsRowRefresher.rebuildScreenInPlace(mc.gui.screen());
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
        int clickX = button.getX() + TabsMenu.getAnimatedXOffset() + Math.max(2, TabsMenu.effectiveTabWidth() / 2);
        int clickY = button.getY() + TabsMenu.getAnimatedYOffset() + Math.max(2, TabsMenu.effectiveTabHeight() / 2);
        NeoForge.EVENT_BUS.post(new ScreenEvent.MouseButtonPressed.Pre(
                screen, new MouseButtonEvent(clickX, clickY, new MouseButtonInfo(1, 0)), false));
    }

    static int firstVisibleBackpackIndex(Screen screen) {
        var buttons = backpackButtons(screen);
        return buttons.isEmpty() ? -1 : ((ModTabsBackpackTab) buttons.getFirst().tabBase).visualIndex();
    }

    static void clickFirstVisibleBackpackTab(Minecraft mc) {
        TabButton button = backpackButtons(mc.gui.screen()).getFirst();
        int clickX = button.getX() + TabsMenu.getAnimatedXOffset() + Math.max(2, TabsMenu.effectiveTabWidth() / 2);
        int clickY = button.getY() + TabsMenu.getAnimatedYOffset() + Math.max(2, TabsMenu.effectiveTabHeight() / 2);
        var press = new ScreenEvent.MouseButtonPressed.Pre(
                mc.gui.screen(), new MouseButtonEvent(clickX, clickY, new MouseButtonInfo(0, 0)), false);
        NeoForge.EVENT_BUS.post(press);
        ClientSmoke.require(press.isCanceled() && ModTabsInteractionHandler.gestureActive(),
                "Mod Tabs click press captured");
        var release = new ScreenEvent.MouseButtonReleased.Pre(
                mc.gui.screen(), new MouseButtonEvent(clickX, clickY, new MouseButtonInfo(0, 0)));
        NeoForge.EVENT_BUS.post(release);
        ClientSmoke.require(release.isCanceled() && !ModTabsInteractionHandler.gestureActive(),
                "Mod Tabs click release triggers open");
    }

    static void registerSecondaryScreen(Class<? extends Screen> cls) {
        TabsMenu.registerScreenWithAllTabs(cls, p -> 176, p -> 166);
        TabsMenu.finalizePendingRegistrations();
    }

    static void dragFirstBeyondLast(Minecraft mc, boolean expectLastGlobal) {
        ClientSmoke.require(!TabsMenu.isEditing(mc.gui.screen()), "Mod Tabs not in edit mode");
        var buttons = backpackButtons(mc.gui.screen());
        var first = buttons.getFirst();
        var last = buttons.getLast();
        int movingVisualIndex = ((ModTabsBackpackTab) first.tabBase).visualIndex();
        var visibleBefore = BackpackCatalogService.visible(mc.player);
        UUID moving = visibleBefore.get(movingVisualIndex).uuid().orElseThrow();

        int ax = TabsMenu.getAnimatedXOffset();
        int ay = TabsMenu.getAnimatedYOffset();
        int startX = first.getX() + ax + Math.max(2, TabsMenu.effectiveTabWidth() / 2);
        int y = first.getY() + ay + Math.max(2, TabsMenu.effectiveTabHeight() / 2);
        int x = last.getX() + ax + TabsMenu.effectiveTabWidth() + 2;
        var press = new ScreenEvent.MouseButtonPressed.Pre(
                mc.gui.screen(), new MouseButtonEvent(startX, y, new MouseButtonInfo(0, 0)), false);
        NeoForge.EVENT_BUS.post(press);
        ClientSmoke.require(press.isCanceled() && ModTabsInteractionHandler.gestureActive(),
                "Mod Tabs drag press captured");
        GuiGraphicsExtractor gui = new GuiGraphicsExtractor(mc, new GuiRenderState(), x, y);
        ModTabsInteractionHandler.onRenderPost(new ScreenEvent.Render.Post(mc.gui.screen(), gui, x, y, 0));
        NeoForge.EVENT_BUS.post(new ScreenEvent.MouseButtonReleased.Pre(
                mc.gui.screen(), new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0))));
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
