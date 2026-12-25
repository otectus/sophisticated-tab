package dev.otectus.sophisticatedtab.smoke;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.compat.legendarytabs.BackToInventoryTab;
import dev.otectus.sophisticatedtab.client.compat.legendarytabs.BackpackTab;
import dev.otectus.sophisticatedtab.client.compat.legendarytabs.LegendaryTabsCompat;
import dev.otectus.sophisticatedtab.client.compat.legendarytabs.LegendaryTabsInteractionHandler;
import dev.otectus.sophisticatedtab.client.compat.legendarytabs.SettingsTab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import sfiomn.legendarytabs.api.tabs_menu.TabsMenu;
import sfiomn.legendarytabs.client.screens.NextTabsButton;
import sfiomn.legendarytabs.client.screens.TabButton;

/** Host-isolated smoke helpers for Legendary Tabs on 1.20.1 Forge. */
final class LtSmokeHelper {

    private LtSmokeHelper() {}

    static List<TabButton> backpackButtons(Screen screen) {
        return screen.children().stream()
                .filter(c -> c instanceof TabButton b && b.tabBase instanceof BackpackTab)
                .map(c -> (TabButton) c)
                .sorted(Comparator.comparingInt(TabButton::getX))
                .toList();
    }

    static int countBackpackButtons(Screen screen) {
        return (int) screen.children().stream()
                .filter(c -> c instanceof TabButton b && b.tabBase instanceof BackpackTab)
                .count();
    }

    static boolean hasNativeDuplicate(Screen screen) {
        return screen.children().stream()
                .anyMatch(c -> c instanceof TabButton b && b.tabBase.getId().equals("sophisticated_backpacks"));
    }

    static int countReturnTabs(Screen screen) {
        return (int) screen.children().stream()
                .filter(c -> c instanceof TabButton b && b.tabBase instanceof BackToInventoryTab)
                .count();
    }

    static boolean hasSettingsTab(Screen screen) {
        return screen.children().stream()
                .anyMatch(c -> c instanceof TabButton b && b.tabBase instanceof SettingsTab);
    }

    static boolean hasAnyTabButton(Screen screen) {
        return screen.children().stream().anyMatch(c -> c instanceof TabButton);
    }

    static boolean hasNextPageButton(Screen screen) {
        return screen.children().stream().anyMatch(c -> c instanceof NextTabsButton);
    }

    static void nextPage(Screen screen) {
        TabsMenu.nextTabButtons(screen);
    }

    static void openBackpackTab(Player player, int index) {
        LegendaryTabsCompat.backpackTabs().get(index).openTargetScreen(player);
    }

    static boolean isBackpackTabActive(Screen screen, int index) {
        return LegendaryTabsCompat.backpackTabs().get(index).isCurrentlyUsed(screen);
    }

    static void openSettings(Player player) {
        LegendaryTabsCompat.settingsTab().openTargetScreen(player);
    }

    static void rightClickFirstBackpackTab(Screen screen) {
        TabButton button = backpackButtons(screen).get(0);
        MinecraftForge.EVENT_BUS.post(
                new ScreenEvent.MouseButtonPressed.Pre(screen, button.getX() + 5, button.getY() + 5, 1));
    }

    static void registerSecondaryScreen(Class<? extends Screen> cls) {
        TabsMenu.ensureScreenInfo(cls, p -> 176, p -> 166, null, 0, 0);
    }

    static void dragFirstBeyondLast(Minecraft mc, boolean expectLastGlobal) {
        var buttons = backpackButtons(mc.screen);
        var first = buttons.get(0);
        var last = buttons.get(buttons.size() - 1);
        int movingVisualIndex = ((BackpackTab) first.tabBase).index();
        var visibleBefore = BackpackCatalogService.visible(mc.player);
        UUID moving = visibleBefore.get(movingVisualIndex).uuid().orElseThrow();

        int x = last.getX() + last.getWidth() + 2;
        int y = first.getY() + 5;
        var press = new ScreenEvent.MouseButtonPressed.Pre(mc.screen, first.getX() + 5, y, 0);
        MinecraftForge.EVENT_BUS.post(press);
        ClientSmoke.require(press.isCanceled() && LegendaryTabsInteractionHandler.gestureActive(),
                "LT drag press captured");
        GuiGraphics gui = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        LegendaryTabsInteractionHandler.onRenderPost(new ScreenEvent.Render.Post(mc.screen, gui, x, y, 0));
        gui.flush();
        MinecraftForge.EVENT_BUS.post(new ScreenEvent.MouseButtonReleased.Pre(mc.screen, x, y, 0));
        ClientSmoke.require(!LegendaryTabsInteractionHandler.gestureActive(),
                "LT drag release clears gesture");

        var visibleAfter = BackpackCatalogService.visible(mc.player);
        if (expectLastGlobal) {
            ClientSmoke.require(
                    visibleAfter.get(visibleAfter.size() - 1).uuid().orElseThrow().equals(moving),
                    "LT mouse drag commits rightmost drop");
        } else {
            int lastVisibleIdx = ((BackpackTab) last.tabBase).index();
            ClientSmoke.require(
                    visibleAfter.get(lastVisibleIdx).uuid().orElseThrow().equals(moving),
                    "LT page-2 mouse drag stays bounded to current page");
        }
    }
}
