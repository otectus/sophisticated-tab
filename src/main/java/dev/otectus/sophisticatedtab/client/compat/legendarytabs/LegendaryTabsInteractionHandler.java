package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.blaze3d.systems.RenderSystem;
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
import sfiomn.legendarytabs.api.tabs_menu.TabBase;
import sfiomn.legendarytabs.client.screens.TabButton;

public final class LegendaryTabsInteractionHandler {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/input");

    private static final int MOUSE_BUTTON_LEFT = 0;
    private static final int MOUSE_BUTTON_RIGHT = 1;
    private static final double DRAG_THRESHOLD = 4.0;
    private static final int DROP_INDICATOR_COLOR = 0xFFFFFFFF;
    private static final int DROP_INDICATOR_WIDTH = 2;

    private enum State { IDLE, ARMED, DRAGGING }

    private static State state = State.IDLE;
    private static Screen activeScreen;
    private static int armedIndex = -1;
    private static TabButton armedButton;
    private static double pressX;
    private static List<UUID> visibleSnapshot = List.of();
    private static List<TabSlot> slotSnapshot = List.of();

    public static boolean gestureActive() {
        return state != State.IDLE;
    }

    private LegendaryTabsInteractionHandler() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMousePressedPre(ScreenEvent.MouseButtonPressed.Pre event) {
        int button = event.getButton();
        double mx = event.getMouseX();
        double my = event.getMouseY();
        Screen screen = event.getScreen();

        if (button == MOUSE_BUTTON_RIGHT) {
            handleRightClick(event, screen, mx, my);
            return;
        }
        if (button != MOUSE_BUTTON_LEFT) {
            return;
        }
        handleLeftPress(event, screen, mx, my);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMouseReleasedPre(ScreenEvent.MouseButtonReleased.Pre event) {
        if (event.getButton() != MOUSE_BUTTON_LEFT || state == State.IDLE) {
            return;
        }
        if (event.getScreen() != activeScreen) {
            resetState();
            return;
        }

        double mx = event.getMouseX();
        double my = event.getMouseY();
        boolean cancel = false;

        if (state == State.ARMED) {
            if (armedButton != null && within(armedButton, mx, my)) {
                openBackpackAt(armedIndex);
                cancel = true;
            }
        } else if (state == State.DRAGGING) {
            commitDrop(mx);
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
        if (event.getScreen() != activeScreen) {
            resetState();
            return;
        }
        double mx = event.getMouseX();
        if (state == State.ARMED && Math.abs(mx - pressX) > DRAG_THRESHOLD) {
            state = State.DRAGGING;
        }
        if (state == State.DRAGGING) {
            renderDragOverlay(event.getGuiGraphics(), mx, event.getMouseY());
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
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        Optional<BackpackEntry> entry = entryFor(player, hit.get().backpackTab().index());
        if (entry.isEmpty()) {
            return;
        }
        event.setCanceled(true);
        resetState();
        Minecraft.getInstance().setScreen(
                new BackpackTabContextMenu(screen, entry.get(), hit.get().anchorX(), hit.get().anchorY()));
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
        int idx = hit.get().backpackTab().index();
        if (idx >= visible.size()) {
            return;
        }
        List<UUID> uuids = new ArrayList<>(visible.size());
        for (BackpackEntry e : visible) {
            uuids.add(e.uuid().orElse(null));
        }
        // UUID-less or ambiguous bags still open on normal click; only identified
        // tabs enter drag-arm mode.
        if (uuids.get(idx) == null) {
            return;
        }

        state = State.ARMED;
        activeScreen = screen;
        armedIndex = idx;
        armedButton = hit.get().button();
        pressX = mx;
        visibleSnapshot = uuids;
        slotSnapshot = snapshotSlots(screen);

        event.setCanceled(true);
    }

    private static void openBackpackAt(int idx) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        List<BackpackTab> tabs = LegendaryTabsCompat.backpackTabs();
        if (idx < 0 || idx >= tabs.size()) {
            return;
        }
        tabs.get(idx).openTargetScreen(player);
    }

    private static void commitDrop(double dropX) {
        UUID moving = visibleSnapshot.get(armedIndex);
        if (moving == null) {
            return;
        }

        int pageDropSlot = dropSlotFor(dropX);
        List<Integer> pageIndices = new ArrayList<>(slotSnapshot.size());
        for (TabSlot slot : slotSnapshot) {
            pageIndices.add(slot.index());
        }
        int visualBoundary = Math.max(0, Math.min(visibleSnapshot.size(),
                OrderMath.visibleBoundaryForPage(pageIndices, pageDropSlot)));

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
            LOG.debug("Reordered {} to identified boundary {}", moving, identifiedBoundary);
        }
    }

    private static void renderDragOverlay(GuiGraphics gui, double mx, double my) {
        if (armedIndex < 0 || armedIndex >= visibleSnapshot.size()) {
            return;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        List<BackpackEntry> visible = BackpackCatalogService.visible(player);
        if (armedIndex >= visible.size()) {
            return;
        }

        BackpackEntry entry = visible.get(armedIndex);

        gui.pose().pushPose();
        gui.pose().translate(0, 0, 200);
        RenderSystem.setShaderColor(1f, 1f, 1f, 0.6f);
        gui.renderItem(entry.icon(), (int) mx - 8, (int) my - 8);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        gui.pose().popPose();

        int target = dropSlotFor(mx);
        if (!slotSnapshot.isEmpty()) {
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
            gui.fill(boundaryX, top, boundaryX + DROP_INDICATOR_WIDTH, bottom, DROP_INDICATOR_COLOR);
        }
    }

    public record TabHit(BackpackTab backpackTab, TabButton button, int anchorX, int anchorY) {}

    public record TabSlot(int index, int x, int y, int width, int height) {}

    public static Optional<TabHit> hitTest(Screen screen, double mouseX, double mouseY) {
        if (screen == null) {
            return Optional.empty();
        }
        List<BackpackTab> ours = LegendaryTabsCompat.backpackTabs();
        if (ours.isEmpty()) {
            return Optional.empty();
        }
        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof TabButton button)) {
                continue;
            }
            TabBase underlying = readTabBase(button);
            if (underlying == null) {
                continue;
            }
            BackpackTab match = findMatchingBackpackTab(ours, underlying);
            if (match == null) {
                continue;
            }
            if (within(button, mouseX, mouseY)) {
                return Optional.of(new TabHit(match, button,
                        button.getX(), button.getY() + button.getHeight()));
            }
        }
        return Optional.empty();
    }

    private static Optional<int[]> settingsTabHit(Screen screen, double mouseX, double mouseY) {
        if (screen == null) {
            return Optional.empty();
        }
        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof TabButton button)) {
                continue;
            }
            if (!(readTabBase(button) instanceof SettingsTab)) {
                continue;
            }
            if (within(button, mouseX, mouseY)) {
                return Optional.of(new int[] { button.getX(), button.getY() + button.getHeight() });
            }
        }
        return Optional.empty();
    }

    static List<TabSlot> snapshotSlots(Screen screen) {
        if (screen == null) {
            return List.of();
        }
        List<BackpackTab> ours = LegendaryTabsCompat.backpackTabs();
        if (ours.isEmpty()) {
            return List.of();
        }
        List<TabSlot> slots = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (!(child instanceof TabButton button)) {
                continue;
            }
            TabBase underlying = readTabBase(button);
            if (underlying == null) {
                continue;
            }
            BackpackTab match = findMatchingBackpackTab(ours, underlying);
            if (match == null) {
                continue;
            }
            slots.add(new TabSlot(match.index(), button.getX(), button.getY(),
                    button.getWidth(), button.getHeight()));
        }
        slots.sort(Comparator.comparingInt(TabSlot::x));
        return slots;
    }

    static Optional<BackpackEntry> entryFor(Player player, int index) {
        List<BackpackEntry> visible = BackpackCatalogService.visible(player);
        if (index < 0 || index >= visible.size()) {
            return Optional.empty();
        }
        return Optional.of(visible.get(index));
    }

    private static int dropSlotFor(double mouseX) {
        if (slotSnapshot.isEmpty()) {
            return 0;
        }
        for (int i = 0; i < slotSnapshot.size(); i++) {
            TabSlot s = slotSnapshot.get(i);
            int midpoint = s.x() + s.width() / 2;
            if (mouseX < midpoint) {
                return i;
            }
        }
        return slotSnapshot.size();
    }

    private static boolean within(TabButton b, double mouseX, double mouseY) {
        int x = b.getX();
        int y = b.getY();
        return mouseX >= x && mouseX < x + b.getWidth()
                && mouseY >= y && mouseY < y + b.getHeight();
    }

    private static BackpackTab findMatchingBackpackTab(List<BackpackTab> ours, TabBase target) {
        for (BackpackTab t : ours) {
            if (t == target) {
                return t;
            }
        }
        return null;
    }

    private static TabBase readTabBase(TabButton button) {
        try {
            return button.tabBase;
        } catch (Throwable t) {
            LOG.warn("Could not read TabButton.tabBase ({}); disabling tab interaction.", t.toString());
            return null;
        }
    }

    private static void resetState() {
        state = State.IDLE;
        activeScreen = null;
        armedIndex = -1;
        armedButton = null;
        visibleSnapshot = List.of();
        slotSnapshot = List.of();
    }
}
