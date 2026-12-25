package dev.otectus.sophisticatedtab.client.compat.modtabs;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.catalog.BackpackEntry;
import dev.otectus.sophisticatedtab.client.gui.BackpackTabContextMenu;
import dev.otectus.sophisticatedtab.client.gui.SettingsTabContextMenu;
import dev.otectus.sophisticatedtab.client.prefs.BackpackTabPreferences;
import dev.otectus.sophisticatedtab.client.util.OrderMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vodmordia.modtabs.api.tabs_menu.TabBase;
import vodmordia.modtabs.api.tabs_menu.TabsMenu;
import vodmordia.modtabs.client.screens.TabButton;
import vodmordia.modtabs.layout.TabOrder;

public final class ModTabsInteractionHandler {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/modtabs-input");

    private static final int MOUSE_BUTTON_LEFT = 0;
    private static final int MOUSE_BUTTON_RIGHT = 1;
    private static final double DRAG_THRESHOLD = 4.0;
    private static final long LONG_PRESS_CUE_DELAY_MS = 120L;
    private static final long LONG_PRESS_EDIT_MS = 1_500L;
    private static final int DROP_INDICATOR_COLOR = 0xFFFFFFFF;
    private static final int DROP_INDICATOR_WIDTH = 2;
    private static final int LONG_PRESS_BG_COLOR = 0x90000000;
    private static final int LONG_PRESS_FILL_COLOR = 0xFF45E8C6;

    private enum State { IDLE, ARMED, DRAGGING }

    private static State state = State.IDLE;
    private static Screen activeScreen;
    private static int armedIndex = -1;
    private static BackpackEntry armedEntry;
    private static TabButton armedButton;
    private static double pressLocalX;
    private static double pressLocalY;
    private static long pressTimeMs;
    private static boolean pressRightToLeft;
    private static List<UUID> visibleSnapshot = List.of();
    private static List<TabSlot> slotSnapshot = List.of();

    public static boolean gestureActive() {
        return state != State.IDLE;
    }

    private ModTabsInteractionHandler() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMousePressedPre(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (screen == null || TabsMenu.isEditing(screen)) {
            if (state != State.IDLE) {
                resetState();
            }
            return;
        }
        int button = event.getButton();
        double mx = event.getMouseX();
        double my = event.getMouseY();

        if (button == MOUSE_BUTTON_RIGHT) {
            handleRightClick(event, screen, mx, my);
            return;
        }
        if (button == MOUSE_BUTTON_LEFT) {
            handleLeftPress(event, screen, mx, my);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseReleasedPre(ScreenEvent.MouseButtonReleased.Pre event) {
        if (event.getButton() != MOUSE_BUTTON_LEFT || state == State.IDLE) {
            return;
        }
        if (event.getScreen() != activeScreen || TabsMenu.isEditing(activeScreen)) {
            resetState();
            return;
        }

        double mx = event.getMouseX();
        double my = event.getMouseY();
        boolean cancel = false;

        if (state == State.ARMED) {
            if (armedEntry != null && armedButton != null && armedButton.isMouseOver(mx, my)) {
                TabsMenu.markScreenOpenedViaTab(activeScreen);
                if (!BackpackOpenCoordinator.openBackpack(armedEntry)) {
                    TabsMenu.clearTabScreenTracking();
                }
                cancel = true;
            }
        } else if (state == State.DRAGGING) {
            double[] local = toBarLocal(mx, my);
            commitDrop(local[0]);
            cancel = true;
        }
        resetState();
        if (cancel) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderPost(ScreenEvent.Render.Post event) {
        if (state == State.IDLE) {
            return;
        }
        if (event.getScreen() != activeScreen || TabsMenu.isEditing(activeScreen)) {
            resetState();
            return;
        }
        double mx = event.getMouseX();
        double my = event.getMouseY();
        double[] local = toBarLocal(mx, my);

        if (state == State.ARMED) {
            if (!slotSnapshot.isEmpty() && Math.abs(local[0] - pressLocalX) > DRAG_THRESHOLD) {
                state = State.DRAGGING;
            } else if (armedButton != null
                    && armedButton.isMouseOver(mx, my)
                    && Math.hypot(local[0] - pressLocalX, local[1] - pressLocalY) <= DRAG_THRESHOLD) {
                long elapsed = System.currentTimeMillis() - pressTimeMs;
                if (elapsed >= LONG_PRESS_EDIT_MS) {
                    Screen targetScreen = activeScreen;
                    resetState();
                    TabsMenu.enterEditMode(targetScreen);
                    return;
                }
                if (elapsed >= LONG_PRESS_CUE_DELAY_MS) {
                    float progress = Math.min(1.0f,
                            (float) (elapsed - LONG_PRESS_CUE_DELAY_MS)
                                    / (float) (LONG_PRESS_EDIT_MS - LONG_PRESS_CUE_DELAY_MS));
                    renderLongPressCue(event.getGuiGraphics(), armedButton, progress);
                }
            }
        }
        if (state == State.DRAGGING) {
            renderDragOverlay(event.getGuiGraphics(), mx, my, local[0]);
        }
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        if (state != State.IDLE && event.getScreen() == activeScreen) {
            resetState();
        }
    }

    private static void handleRightClick(ScreenEvent.MouseButtonPressed.Pre event,
                                         Screen screen, double mx, double my) {
        Optional<TabHit> hit = hitTest(screen, mx, my);
        if (hit.isEmpty()) {
            Optional<int[]> settingsAnchor = settingsTabHit(screen, mx, my);
            if (settingsAnchor.isPresent()) {
                event.setCanceled(true);
                resetState();
                Minecraft.getInstance().setScreen(
                        new SettingsTabContextMenu(screen, settingsAnchor.get()[0], settingsAnchor.get()[1]));
            }
            return;
        }
        event.setCanceled(true);
        resetState();
        Minecraft.getInstance().setScreen(
                new BackpackTabContextMenu(screen, hit.get().tab().entry(), hit.get().anchorX(), hit.get().anchorY()));
    }

    private static void handleLeftPress(ScreenEvent.MouseButtonPressed.Pre event,
                                        Screen screen, double mx, double my) {
        if (state != State.IDLE) {
            resetState();
        }
        Optional<TabHit> hit = hitTest(screen, mx, my);
        if (hit.isEmpty()) {
            return;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        List<BackpackEntry> visible = BackpackCatalogService.visible(player);
        int idx = hit.get().tab().visualIndex();
        if (idx < 0 || idx >= visible.size()) {
            return;
        }
        List<UUID> uuids = new ArrayList<>(visible.size());
        for (BackpackEntry e : visible) {
            uuids.add(e.uuid().orElse(null));
        }

        double[] local = toBarLocal(mx, my);
        state = State.ARMED;
        activeScreen = screen;
        armedIndex = idx;
        armedEntry = hit.get().tab().entry();
        armedButton = hit.get().button();
        pressLocalX = local[0];
        pressLocalY = local[1];
        pressTimeMs = System.currentTimeMillis();
        pressRightToLeft = TabsMenu.currentTabOrder() == TabOrder.RIGHT_TO_LEFT;
        visibleSnapshot = uuids;
        slotSnapshot = snapshotSlots(screen);

        // If unidentified, allow click/long-press cleanly while skipping drag commit.
        if (uuids.get(idx) == null) {
            slotSnapshot = List.of();
        }

        event.setCanceled(true);
    }

    private static void commitDrop(double dropLocalX) {
        if (armedIndex < 0 || armedIndex >= visibleSnapshot.size()) {
            return;
        }
        UUID moving = visibleSnapshot.get(armedIndex);
        if (moving == null || slotSnapshot.isEmpty()) {
            return;
        }

        int pageDropSlot = dropSlotFor(dropLocalX);
        List<Integer> pageIndices = new ArrayList<>(slotSnapshot.size());
        for (TabSlot slot : slotSnapshot) {
            pageIndices.add(slot.index());
        }
        int visualBoundary = Math.max(0, Math.min(visibleSnapshot.size(),
                OrderMath.visibleBoundaryForVisualPage(pageIndices, pageDropSlot, pressRightToLeft)));

        List<UUID> identifiedVisible = new ArrayList<>(visibleSnapshot.size());
        int identifiedBoundary = 0;
        for (int i = 0; i < visibleSnapshot.size(); i++) {
            UUID id = visibleSnapshot.get(i);
            if (id == null) {
                continue;
            }
            if (i < visualBoundary) {
                identifiedBoundary++;
            }
            identifiedVisible.add(id);
        }

        if (BackpackTabPreferences.reorderVisible(moving, identifiedBoundary, identifiedVisible)) {
            LOG.debug("Reordered {} to identified boundary {} (Mod Tabs, rtl={})",
                    moving, identifiedBoundary, pressRightToLeft);
            BackpackCatalogService.invalidate();
            ModTabsRowRefresher.requestRefresh();
        }
    }

    private static void renderLongPressCue(GuiGraphics gui, TabButton button, float progress) {
        double localCenterX = renderedX(button) + renderedWidth(button) / 2.0;
        double localCenterY = renderedY(button) + renderedHeight(button) / 2.0;
        double[] screenCenter = toScreenPoint(localCenterX, localCenterY);
        int barW = 16;
        int barH = 3;
        int x0 = (int) Math.round(screenCenter[0]) - barW / 2;
        int y0 = (int) Math.round(screenCenter[1]) - barH / 2;
        int fillW = Math.max(1, Math.round(barW * progress));
        gui.pose().pushPose();
        gui.pose().translate(0, 0, 250);
        gui.fill(x0 - 1, y0 - 1, x0 + barW + 1, y0 + barH + 1, LONG_PRESS_BG_COLOR);
        gui.fill(x0, y0, x0 + fillW, y0 + barH, LONG_PRESS_FILL_COLOR);
        gui.pose().popPose();
    }

    private static void renderDragOverlay(GuiGraphics gui, double mx, double my, double localMouseX) {
        if (armedEntry == null) {
            return;
        }
        gui.pose().pushPose();
        gui.pose().translate(0, 0, 200);
        RenderSystem.setShaderColor(1f, 1f, 1f, 0.6f);
        gui.renderItem(armedEntry.icon(), (int) mx - 8, (int) my - 8);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        gui.pose().popPose();

        if (slotSnapshot.isEmpty()) {
            return;
        }
        int target = dropSlotFor(localMouseX);
        int boundaryX;
        int top;
        int bottom;
        if (target <= 0) {
            TabSlot first = slotSnapshot.get(0);
            boundaryX = first.x();
            top = first.y();
            bottom = first.y() + first.height();
        } else if (target >= slotSnapshot.size()) {
            TabSlot last = slotSnapshot.get(slotSnapshot.size() - 1);
            boundaryX = last.x() + last.width();
            top = last.y();
            bottom = last.y() + last.height();
        } else {
            TabSlot left = slotSnapshot.get(target - 1);
            TabSlot right = slotSnapshot.get(target);
            boundaryX = (left.x() + left.width() + right.x()) / 2 - DROP_INDICATOR_WIDTH / 2;
            top = Math.min(left.y(), right.y());
            bottom = Math.max(left.y() + left.height(), right.y() + right.height());
        }

        float rotation = TabsMenu.currentEffectiveRotation();
        gui.pose().pushPose();
        gui.pose().translate(0, 0, 200);
        if (rotation != 0.0f) {
            double[] center = TabsMenu.barCenter();
            gui.pose().translate(center[0], center[1], 0.0);
            gui.pose().mulPose(Axis.ZP.rotationDegrees(rotation));
            gui.pose().translate(-center[0], -center[1], 0.0);
        }
        gui.fill(boundaryX, top, boundaryX + DROP_INDICATOR_WIDTH, bottom, DROP_INDICATOR_COLOR);
        gui.pose().popPose();
    }

    public record TabHit(ModTabsBackpackTab tab, TabButton button, int anchorX, int anchorY) {}

    public record TabSlot(int index, int x, int y, int width, int height) {}

    private static Optional<TabHit> hitTest(Screen screen, double mouseX, double mouseY) {
        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof TabButton button)) {
                continue;
            }
            TabBase underlying = readTabBase(button);
            if (!(underlying instanceof ModTabsBackpackTab backpackTab)) {
                continue;
            }
            if (button.isMouseOver(mouseX, mouseY)) {
                int[] anchor = contextAnchorFor(button);
                return Optional.of(new TabHit(backpackTab, button, anchor[0], anchor[1]));
            }
        }
        return Optional.empty();
    }

    private static Optional<int[]> settingsTabHit(Screen screen, double mouseX, double mouseY) {
        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof TabButton button)) {
                continue;
            }
            if (!(readTabBase(button) instanceof ModTabsSettingsTab)) {
                continue;
            }
            if (button.isMouseOver(mouseX, mouseY)) {
                return Optional.of(contextAnchorFor(button));
            }
        }
        return Optional.empty();
    }

    private static int[] contextAnchorFor(TabButton button) {
        double[] screenPos = toScreenPoint(renderedX(button), renderedY(button) + renderedHeight(button));
        return new int[] { (int) Math.round(screenPos[0]), (int) Math.round(screenPos[1]) };
    }

    private static double[] toBarLocal(double screenX, double screenY) {
        float rotation = TabsMenu.currentEffectiveRotation();
        if (rotation == 0.0f) {
            return new double[] { screenX, screenY };
        }
        double[] center = TabsMenu.barCenter();
        return TabsMenu.inverseRotatePoint(screenX, screenY, center[0], center[1], rotation);
    }

    private static double[] toScreenPoint(double localX, double localY) {
        float rotation = TabsMenu.currentEffectiveRotation();
        if (rotation == 0.0f) {
            return new double[] { localX, localY };
        }
        double[] center = TabsMenu.barCenter();
        return TabsMenu.rotatePoint(localX, localY, center[0], center[1], rotation);
    }

    private static List<TabSlot> snapshotSlots(Screen screen) {
        List<TabSlot> slots = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof TabButton button)) {
                continue;
            }
            TabBase underlying = readTabBase(button);
            if (!(underlying instanceof ModTabsBackpackTab backpackTab)) {
                continue;
            }
            slots.add(new TabSlot(backpackTab.visualIndex(),
                    renderedX(button), renderedY(button),
                    renderedWidth(button), renderedHeight(button)));
        }
        slots.sort(Comparator.comparingInt(TabSlot::x));
        return slots;
    }

    private static int renderedX(TabButton button) {
        return button.getX() + TabsMenu.getAnimatedXOffset();
    }

    private static int renderedY(TabButton button) {
        return button.getY() + TabsMenu.getAnimatedYOffset();
    }

    private static int renderedWidth(TabButton button) {
        int w = TabsMenu.tabWidth(button.isFeatured());
        return w > 0 ? w : button.getWidth();
    }

    private static int renderedHeight(TabButton button) {
        int h = TabsMenu.tabHeight(button.isFeatured());
        return h > 0 ? h : button.getHeight();
    }

    private static int dropSlotFor(double localMouseX) {
        if (slotSnapshot.isEmpty()) {
            return 0;
        }
        for (int i = 0; i < slotSnapshot.size(); i++) {
            TabSlot s = slotSnapshot.get(i);
            int midpoint = s.x() + s.width() / 2;
            if (localMouseX < midpoint) {
                return i;
            }
        }
        return slotSnapshot.size();
    }

    private static TabBase readTabBase(TabButton button) {
        try {
            return button.tabBase;
        } catch (Throwable t) {
            LOG.warn("Could not read Mod Tabs TabButton.tabBase: {}", t.toString());
            return null;
        }
    }

    private static void resetState() {
        state = State.IDLE;
        activeScreen = null;
        armedIndex = -1;
        armedEntry = null;
        armedButton = null;
        pressRightToLeft = false;
        visibleSnapshot = List.of();
        slotSnapshot = List.of();
    }
}
