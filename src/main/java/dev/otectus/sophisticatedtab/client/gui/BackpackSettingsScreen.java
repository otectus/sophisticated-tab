package dev.otectus.sophisticatedtab.client.gui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogSnapshot;
import dev.otectus.sophisticatedtab.client.catalog.BackpackEntry;
import dev.otectus.sophisticatedtab.client.gui.theme.GuiTheme;
import dev.otectus.sophisticatedtab.client.gui.theme.ThemeColor;
import dev.otectus.sophisticatedtab.client.host.HostManager;
import dev.otectus.sophisticatedtab.client.prefs.BackpackTabPreferences;
import dev.otectus.sophisticatedtab.client.prefs.PreferenceProfile;
import dev.otectus.sophisticatedtab.client.prefs.PreferenceState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;

/**
 * Texture-based vanilla-style Settings screen with a persistent top tab row,
 * strip-order management, tab cap & Settings-tab visibility controls,
 * interactive scrollbar, and live backpack visibility / ordering controls.
 */
public final class BackpackSettingsScreen extends Screen {

    private static final ItemStack PLACEHOLDER_ICON = new ItemStack(Items.BARRIER);
    private static final long CONFIRM_WINDOW_MS = 3_000L;
    private static final int FOOTER_BTN_HEIGHT = 20;
    private static final int PILL_HEIGHT = 14;
    private static final int EYE_SIZE = 9;
    private static final int ARROW_BTN_W = 13;
    private static final int ARROW_GAP = 2;

    private enum PendingAction { NONE, RESET_ORDER, RESET_HIDDEN }

    private final Screen parent;
    private final BackpackEntry returnBackpack;
    private final boolean parentWasNonInventoryContainer;

    private int panelWidth;
    private int panelHeight;
    private int visibleRows;
    private int panelX;
    private int panelY;
    private int wellX;
    private int wellY;
    private int wellW;
    private int wellH;
    private int listX;
    private int listY;
    private int listW;
    private int listH;
    private int scrollTrackX;
    private int scrollTrackY;
    private int scrollTrackW;
    private int scrollTrackH;

    private int scrollOffset;
    private boolean draggingScrollbar;
    private int scrollbarGrabOffsetY;

    private List<Row> rows = List.of();
    private List<UUID> identifiedOrderedIds = List.of();
    private int orderedVisibleCount;
    private List<Component> pendingTooltip;

    private Button settingsTabToggleBtn;
    private Button maxTabsMinusBtn;
    private Button maxTabsValueBtn;
    private Button maxTabsPlusBtn;
    private Button resetOrderBtn;
    private Button resetHiddenBtn;
    private Button cleanUnusedBtn;
    private Button doneBtn;

    private PendingAction pendingAction = PendingAction.NONE;
    private long pendingConfirmAt;

    public BackpackSettingsScreen(Screen parent) {
        super(Component.translatable("gui.sophisticatedtab.settings.title"));
        this.parent = parent;
        this.returnBackpack = captureReturnBackpack(parent);
        this.parentWasNonInventoryContainer = parent instanceof AbstractContainerScreen<?>
                && !(parent instanceof InventoryScreen);
    }

    private static BackpackEntry captureReturnBackpack(Screen parent) {
        if (!(parent instanceof BackpackScreen)) {
            return null;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return null;
        }
        for (BackpackEntry entry : BackpackCatalogService.allCarried(player)) {
            if (BackpackCatalogService.isEntryActive(entry, parent, player)) {
                return entry;
            }
        }
        return null;
    }

    public static int tabHostWidth(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.gui.screen() instanceof BackpackSettingsScreen bs && bs.width > 0) {
            return SettingsLayoutMath.computePanelWidth(bs.width);
        }
        if (mc != null && mc.getWindow() != null && mc.getWindow().getGuiScaledWidth() > 0) {
            return SettingsLayoutMath.computePanelWidth(mc.getWindow().getGuiScaledWidth());
        }
        return SettingsLayoutMath.TARGET_WIDTH;
    }

    public static int tabHostHeight(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.gui.screen() instanceof BackpackSettingsScreen bs && bs.height > 0) {
            return SettingsLayoutMath.computePanelHeight(bs.height);
        }
        if (mc != null && mc.getWindow() != null && mc.getWindow().getGuiScaledHeight() > 0) {
            return SettingsLayoutMath.computePanelHeight(mc.getWindow().getGuiScaledHeight());
        }
        return SettingsLayoutMath.HEADER_HEIGHT
                + SettingsLayoutMath.WELL_BORDER * 2
                + SettingsLayoutMath.MAX_VISIBLE_ROWS * SettingsLayoutMath.ROW_HEIGHT
                + SettingsLayoutMath.FOOTER_HEIGHT;
    }

    public int panelLeft() {
        return panelX;
    }

    public int panelTop() {
        return panelY;
    }

    public void rebuildScreenWidgets() {
        this.rebuildWidgets();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Extracted explicitly at the start of extractRenderState.
    }

    @Override
    protected void init() {
        draggingScrollbar = false;

        panelWidth = SettingsLayoutMath.computePanelWidth(this.width);
        panelHeight = SettingsLayoutMath.computePanelHeight(this.height);
        visibleRows = SettingsLayoutMath.computeVisibleRows(this.height);

        panelX = (this.width - panelWidth) / 2;
        panelY = (this.height - panelHeight) / 2;

        wellX = panelX + SettingsLayoutMath.PANEL_PADDING;
        wellY = panelY + SettingsLayoutMath.HEADER_HEIGHT;
        wellW = panelWidth
                - SettingsLayoutMath.PANEL_PADDING * 2
                - SettingsLayoutMath.SCROLLBAR_GAP
                - SettingsLayoutMath.SCROLLBAR_TRACK_WIDTH;
        wellH = visibleRows * SettingsLayoutMath.ROW_HEIGHT + SettingsLayoutMath.WELL_BORDER * 2;

        listX = wellX + SettingsLayoutMath.WELL_BORDER;
        listY = wellY + SettingsLayoutMath.WELL_BORDER;
        listW = wellW - SettingsLayoutMath.WELL_BORDER * 2;
        listH = visibleRows * SettingsLayoutMath.ROW_HEIGHT;

        scrollTrackX = wellX + wellW + SettingsLayoutMath.SCROLLBAR_GAP;
        scrollTrackY = wellY;
        scrollTrackW = SettingsLayoutMath.SCROLLBAR_TRACK_WIDTH;
        scrollTrackH = wellH;

        rebuildRows();

        int innerW = panelWidth - SettingsLayoutMath.PANEL_PADDING * 2;
        int controlsY = panelY + SettingsLayoutMath.TITLE_HEIGHT;
        int controlsH = SettingsLayoutMath.CONTROLS_HEIGHT;
        int controlsGap = 6;
        int stepBtnW = 16;
        int stepGap = 2;
        int rightGroupW = Math.min(144, Math.max(110, innerW - 122));
        int leftToggleW = innerW - rightGroupW - controlsGap;
        int controlsLeftX = panelX + SettingsLayoutMath.PANEL_PADDING;
        int rightX = controlsLeftX + leftToggleW + controlsGap;
        Tooltip maxTabsTooltip = Tooltip.create(
                Component.translatable("gui.sophisticatedtab.settings.maxTabsTooltip"));

        settingsTabToggleBtn = Button.builder(settingsTabToggleLabel(), b -> {
            BackpackTabPreferences.setSettingsTabHidden(!BackpackTabPreferences.isSettingsTabHidden());
            HostManager.requestRefresh();
            refreshScreenAfterMutation();
        }).pos(controlsLeftX, controlsY).size(leftToggleW, controlsH).build();

        maxTabsMinusBtn = Button.builder(Component.literal("-"), b -> adjustMaxTabs(-1))
                .pos(rightX, controlsY).size(stepBtnW, controlsH).tooltip(maxTabsTooltip).build();

        int maxValueW = rightGroupW - (stepBtnW + stepGap) * 2;
        maxTabsValueBtn = Button.builder(maxTabsLabel(), b -> toggleMaxTabs())
                .pos(rightX + stepBtnW + stepGap, controlsY).size(maxValueW, controlsH)
                .tooltip(maxTabsTooltip).build();

        maxTabsPlusBtn = Button.builder(Component.literal("+"), b -> adjustMaxTabs(+1))
                .pos(rightX + rightGroupW - stepBtnW, controlsY).size(stepBtnW, controlsH)
                .tooltip(maxTabsTooltip).build();

        addRenderableWidget(settingsTabToggleBtn);
        addRenderableWidget(maxTabsMinusBtn);
        addRenderableWidget(maxTabsValueBtn);
        addRenderableWidget(maxTabsPlusBtn);

        int footerY = panelY + panelHeight - SettingsLayoutMath.PANEL_PADDING - FOOTER_BTN_HEIGHT;
        int gap = 4;
        int doneW = Math.min(44, Math.max(40, innerW / 6));
        int actionArea = innerW - doneW - gap * 3;
        int btnW = Math.min(80, Math.max(54, actionArea / 3));
        int x = panelX + SettingsLayoutMath.PANEL_PADDING;

        resetOrderBtn = Button.builder(
                Component.translatable("gui.sophisticatedtab.settings.resetOrder"),
                b -> armOrCommitReset(PendingAction.RESET_ORDER, b, BackpackTabPreferences::resetOrder))
                .pos(x, footerY).size(btnW, FOOTER_BTN_HEIGHT).build();
        x += btnW + gap;

        resetHiddenBtn = Button.builder(
                Component.translatable("gui.sophisticatedtab.settings.resetHidden"),
                b -> armOrCommitReset(PendingAction.RESET_HIDDEN, b, BackpackTabPreferences::resetHidden))
                .pos(x, footerY).size(btnW, FOOTER_BTN_HEIGHT).build();
        x += btnW + gap;

        cleanUnusedBtn = Button.builder(
                Component.translatable("gui.sophisticatedtab.settings.cleanUnused"),
                b -> {
                    if (BackpackTabPreferences.cleanUnused(currentlyCarriedUuids())) {
                        HostManager.requestRefresh();
                        refreshScreenAfterMutation();
                    } else {
                        rebuildRows();
                    }
                })
                .pos(x, footerY).size(btnW, FOOTER_BTN_HEIGHT).build();

        doneBtn = Button.builder(
                Component.translatable("gui.sophisticatedtab.settings.done"),
                b -> back())
                .pos(panelX + panelWidth - SettingsLayoutMath.PANEL_PADDING - doneW, footerY)
                .size(doneW, FOOTER_BTN_HEIGHT).build();

        if (pendingAction == PendingAction.RESET_ORDER) {
            resetOrderBtn.setMessage(Component.translatable("gui.sophisticatedtab.settings.confirm"));
        } else if (pendingAction == PendingAction.RESET_HIDDEN) {
            resetHiddenBtn.setMessage(Component.translatable("gui.sophisticatedtab.settings.confirm"));
        }

        addRenderableWidget(resetOrderBtn);
        addRenderableWidget(resetHiddenBtn);
        addRenderableWidget(cleanUnusedBtn);
        addRenderableWidget(doneBtn);
    }

    private Component settingsTabToggleLabel() {
        return Component.translatable(BackpackTabPreferences.isSettingsTabHidden()
                ? "gui.sophisticatedtab.settings.settingsTabHidden"
                : "gui.sophisticatedtab.settings.settingsTabShown");
    }

    private Component maxTabsLabel() {
        int max = BackpackTabPreferences.maxBackpackTabs();
        return max <= 0
                ? Component.translatable("gui.sophisticatedtab.settings.maxTabsAll")
                : Component.translatable("gui.sophisticatedtab.settings.maxTabsValue", max);
    }

    private void adjustMaxTabs(int direction) {
        int step = Minecraft.getInstance().hasShiftDown() ? 5 : 1;
        int current = BackpackTabPreferences.maxBackpackTabs();
        int next;
        if (direction < 0) {
            if (current == 0) {
                next = orderedVisibleCount > 1
                        ? Math.max(1, Math.min(PreferenceState.MAX_BACKPACK_TAB_POOL, orderedVisibleCount - step))
                        : 1;
            } else if (current - step <= 0) {
                next = 0;
            } else {
                next = current - step;
            }
        } else {
            if (current == 0) {
                next = Math.min(PreferenceState.MAX_BACKPACK_TAB_POOL, step);
            } else if (current + step > PreferenceState.MAX_BACKPACK_TAB_POOL) {
                next = 0;
            } else {
                next = current + step;
            }
        }
        if (BackpackTabPreferences.setMaxBackpackTabs(next)) {
            HostManager.requestRefresh();
            refreshScreenAfterMutation();
        }
    }

    private void toggleMaxTabs() {
        int current = BackpackTabPreferences.maxBackpackTabs();
        int next = current > 0
                ? 0
                : Math.max(1, Math.min(PreferenceState.MAX_BACKPACK_TAB_POOL,
                        orderedVisibleCount > 0 ? orderedVisibleCount : 8));
        if (BackpackTabPreferences.setMaxBackpackTabs(next)) {
            HostManager.requestRefresh();
            refreshScreenAfterMutation();
        }
    }

    private void rebuildRows() {
        Player player = Minecraft.getInstance().player;
        List<Row> next = new ArrayList<>();
        Set<UUID> carriedUuids = new HashSet<>();
        identifiedOrderedIds = List.of();
        orderedVisibleCount = 0;

        if (player != null) {
            BackpackCatalogService.invalidate();
            BackpackCatalogSnapshot snap = BackpackCatalogService.snapshot(player);
            int maxTabs = BackpackTabPreferences.maxBackpackTabs();
            List<BackpackEntry> orderedVisible = snap.orderedVisible();
            List<BackpackEntry> hidden = snap.hidden();
            identifiedOrderedIds = snap.identifiedOrderedVisibleIds();
            orderedVisibleCount = orderedVisible.size();

            if (!orderedVisible.isEmpty() || !hidden.isEmpty()) {
                next.add(Row.header(Component.translatable("gui.sophisticatedtab.settings.section.carried")));
                for (int i = 0; i < orderedVisible.size(); i++) {
                    BackpackEntry entry = orderedVisible.get(i);
                    UUID id = entry.uuid().orElse(null);
                    if (id != null) {
                        carriedUuids.add(id);
                    }
                    boolean capped = maxTabs > 0 && i >= maxTabs;
                    boolean canUp = id != null
                            && PreferenceProfile.canMoveWithinVisible(id, -1, identifiedOrderedIds);
                    boolean canDown = id != null
                            && PreferenceProfile.canMoveWithinVisible(id, +1, identifiedOrderedIds);
                    next.add(Row.carried(entry, id, false, capped, canUp, canDown));
                }
                for (BackpackEntry entry : hidden) {
                    UUID id = entry.uuid().orElse(null);
                    if (id != null) {
                        carriedUuids.add(id);
                    }
                    next.add(Row.carried(entry, id, true, false, false, false));
                }
            }
        }

        PreferenceProfile prefs = BackpackTabPreferences.current();
        Set<UUID> savedNotCarried = new LinkedHashSet<>();
        for (UUID u : prefs.order()) {
            if (!carriedUuids.contains(u)) savedNotCarried.add(u);
        }
        for (UUID u : prefs.hidden()) {
            if (!carriedUuids.contains(u)) savedNotCarried.add(u);
        }
        if (!savedNotCarried.isEmpty()) {
            next.add(Row.header(Component.translatable("gui.sophisticatedtab.settings.section.saved")));
            for (UUID u : savedNotCarried) {
                next.add(Row.unknown(u));
            }
        }

        if (next.isEmpty()) {
            next.add(Row.empty());
        }

        this.rows = next;
        clampScroll();
    }

    private Set<UUID> currentlyCarriedUuids() {
        Player player = Minecraft.getInstance().player;
        if (player == null) return Set.of();
        Set<UUID> out = new HashSet<>();
        for (BackpackEntry entry : BackpackCatalogService.allCarried(player)) {
            entry.uuid().ifPresent(out::add);
        }
        return out;
    }

    private void armOrCommitReset(PendingAction action, Button source, Runnable apply) {
        long now = System.currentTimeMillis();
        if (pendingAction == action && now - pendingConfirmAt < CONFIRM_WINDOW_MS) {
            apply.run();
            clearPendingConfirm();
            HostManager.requestRefresh();
            refreshScreenAfterMutation();
            return;
        }
        clearPendingConfirm();
        pendingAction = action;
        pendingConfirmAt = now;
        source.setMessage(Component.translatable("gui.sophisticatedtab.settings.confirm"));
    }

    private void clearPendingConfirm() {
        if (resetOrderBtn != null) {
            resetOrderBtn.setMessage(Component.translatable("gui.sophisticatedtab.settings.resetOrder"));
        }
        if (resetHiddenBtn != null) {
            resetHiddenBtn.setMessage(Component.translatable("gui.sophisticatedtab.settings.resetHidden"));
        }
        pendingAction = PendingAction.NONE;
        pendingConfirmAt = 0;
    }

    public void onExternalPreferencesChanged() {
        refreshScreenAfterMutation();
    }

    private void refreshScreenAfterMutation() {
        BackpackCatalogService.invalidate();
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.gui.screen() == this) {
            this.rebuildWidgets();
        } else {
            rebuildRows();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        pendingTooltip = null;
        this.extractTransparentBackground(graphics);

        renderPanel(graphics);
        renderListContent(graphics, mouseX, mouseY);
        renderScrollbar(graphics, mouseX, mouseY);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        renderPendingTooltip(graphics, mouseX, mouseY);
        expireConfirmIfStale();
    }

    private void renderPanel(GuiGraphicsExtractor gui) {
        GuiTheme theme = GuiTheme.get();
        theme.draw(gui, "panel", panelX, panelY, panelWidth, panelHeight);
        theme.draw(gui, "well", wellX, wellY, wellW, wellH);

        Component title = this.getTitle();
        int titleX = panelX + (panelWidth - this.font.width(title)) / 2;
        gui.text(this.font, title, titleX, panelY + 7,
                theme.color(ThemeColor.TITLE), theme.titleShadow());
    }

    private void renderListContent(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        GuiTheme theme = GuiTheme.get();
        if (rows.size() == 1 && rows.get(0).kind == RowKind.EMPTY) {
            Component empty = rows.get(0).label;
            int tx = listX + (listW - this.font.width(empty)) / 2;
            int ty = listY + (listH - this.font.lineHeight) / 2;
            gui.text(this.font, empty, tx, ty,
                    theme.color(ThemeColor.EMPTY_TEXT), theme.rowTextShadow());
            return;
        }

        int drawnRows = 0;
        for (int i = scrollOffset; i < rows.size() && drawnRows < visibleRows; i++) {
            Row r = rows.get(i);
            int y = listY + drawnRows * SettingsLayoutMath.ROW_HEIGHT;
            renderRow(gui, theme, r, listX, y, listW, mouseX, mouseY);
            drawnRows++;
        }
    }

    private void renderRow(GuiGraphicsExtractor gui, GuiTheme theme, Row r, int x, int y, int w, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX < x + w
                && mouseY >= y && mouseY < y + SettingsLayoutMath.ROW_HEIGHT;
        switch (r.kind) {
            case HEADER -> {
                theme.draw(gui, "section_header", x, y + 1, w, SettingsLayoutMath.ROW_HEIGHT - 2);
                gui.text(this.font, r.label, x + 5, y + 5,
                        theme.color(ThemeColor.SECTION_HEADER), theme.rowTextShadow());
            }
            case EMPTY -> {
                int tx = x + (w - this.font.width(r.label)) / 2;
                gui.text(this.font, r.label, tx, y + 5,
                        theme.color(ThemeColor.EMPTY_TEXT), theme.rowTextShadow());
            }
            case CARRIED -> renderCarriedRow(gui, theme, r, x, y, w, hovered, mouseX, mouseY);
            case UNKNOWN -> renderUnknownRow(gui, theme, r, x, y, w, hovered);
        }
    }

    private CarriedRowLayout layoutCarriedRow(Row r, int x, int w) {
        int pillRight = x + w - 2;
        int pillW;
        Component pillLabel;
        if (r.uuid == null) {
            pillLabel = Component.literal("*");
            pillW = Math.max(18, this.font.width(pillLabel) + 10);
        } else {
            pillLabel = r.hidden
                    ? Component.translatable("gui.sophisticatedtab.settings.toggleHidden")
                    : (r.capped
                            ? Component.translatable("gui.sophisticatedtab.settings.toggleCapped")
                            : Component.translatable("gui.sophisticatedtab.settings.toggleVisible"));
            pillW = 3 + EYE_SIZE + 3 + this.font.width(pillLabel) + 4;
        }
        int pillX = pillRight - pillW;
        boolean showArrows = r.uuid != null && !r.hidden && identifiedOrderedIds.size() > 1;
        int downX = showArrows ? pillX - ARROW_GAP - ARROW_BTN_W : -1;
        int upX = showArrows ? downX - ARROW_GAP - ARROW_BTN_W : -1;
        int controlsLeft = showArrows ? upX : pillX;
        int nameX = x + 22;
        int maxNameW = Math.max(16, controlsLeft - 4 - nameX);
        return new CarriedRowLayout(pillX, pillW, pillLabel, showArrows, upX, downX, nameX, maxNameW);
    }

    private void renderCarriedRow(GuiGraphicsExtractor gui, GuiTheme theme, Row r, int x, int y, int w,
                                  boolean hovered, int mouseX, int mouseY) {
        BackpackEntry entry = r.entry;
        UUID id = r.uuid;
        boolean muted = r.hidden || r.capped;

        String plateSprite = muted
                ? (hovered ? "row_muted_hover" : "row_muted")
                : (hovered ? "row_hover" : "row");
        theme.draw(gui, plateSprite, x, y, w, SettingsLayoutMath.ROW_HEIGHT);

        theme.draw(gui, "slot", x + 1, y, 18, 18);
        gui.item(entry.icon(), x + 2, y + 1);

        CarriedRowLayout layout = layoutCarriedRow(r, x, w);
        int pillY = y + 2;

        if (layout.showArrows()) {
            boolean upHovered = hovered && mouseX >= layout.upX() && mouseX < layout.upX() + ARROW_BTN_W
                    && mouseY >= pillY && mouseY < pillY + PILL_HEIGHT;
            boolean downHovered = hovered && mouseX >= layout.downX() && mouseX < layout.downX() + ARROW_BTN_W
                    && mouseY >= pillY && mouseY < pillY + PILL_HEIGHT;

            renderOrderArrow(gui, theme, layout.upX(), pillY, true, r.canMoveUp, upHovered);
            renderOrderArrow(gui, theme, layout.downX(), pillY, false, r.canMoveDown, downHovered);

            if (upHovered && r.canMoveUp) {
                pendingTooltip = List.of(Component.translatable("gui.sophisticatedtab.settings.moveUpTooltip"));
            } else if (downHovered && r.canMoveDown) {
                pendingTooltip = List.of(Component.translatable("gui.sophisticatedtab.settings.moveDownTooltip"));
            }
        }

        if (id == null) {
            theme.draw(gui, "toggle_disabled", layout.pillX(), pillY, layout.pillW(), PILL_HEIGHT);
            int starX = layout.pillX() + (layout.pillW() - this.font.width(layout.pillLabel())) / 2;
            gui.text(this.font, layout.pillLabel(), starX, pillY + 3,
                    theme.color(ThemeColor.BADGE_MUTED_TEXT), theme.rowTextShadow());
            if (hovered) {
                pendingTooltip = List.of(
                        entry.displayName(),
                        Component.translatable("gui.sophisticatedtab.settings.noUuid"));
            }
        } else {
            boolean pillHovered = hovered && mouseX >= layout.pillX() && mouseX < layout.pillX() + layout.pillW()
                    && mouseY >= pillY && mouseY < pillY + PILL_HEIGHT;
            String pillSprite;
            ThemeColor textColor;
            if (r.hidden) {
                pillSprite = hovered ? "toggle_hidden_hover" : "toggle_hidden";
                textColor = ThemeColor.TOGGLE_HIDDEN_TEXT;
            } else if (r.capped) {
                pillSprite = pillHovered ? "toggle_hidden_hover" : "toggle_disabled";
                textColor = ThemeColor.BADGE_MUTED_TEXT;
            } else {
                pillSprite = hovered ? "toggle_visible_hover" : "toggle_visible";
                textColor = ThemeColor.TOGGLE_VISIBLE_TEXT;
            }
            theme.draw(gui, pillSprite, layout.pillX(), pillY, layout.pillW(), PILL_HEIGHT);
            theme.drawNatural(gui, r.hidden ? "eye_hidden" : "eye_visible", layout.pillX() + 3, pillY + 2);
            gui.text(this.font, layout.pillLabel(), layout.pillX() + 3 + EYE_SIZE + 3, pillY + 3,
                    theme.color(textColor), theme.rowTextShadow());

            if (r.capped && pillHovered && pendingTooltip == null) {
                pendingTooltip = List.of(
                        entry.displayName(),
                        Component.translatable("gui.sophisticatedtab.settings.cappedTooltip"));
            }
        }

        Component name = entry.displayName();
        boolean truncated = this.font.width(name) > layout.maxNameW();
        gui.text(this.font, truncate(name, layout.maxNameW()), layout.nameX(), y + 5,
                theme.color(muted ? ThemeColor.ROW_TEXT_HIDDEN : ThemeColor.ROW_TEXT),
                theme.rowTextShadow());
        if (hovered && truncated && id != null && pendingTooltip == null) {
            pendingTooltip = List.of(name);
        }
    }

    private static void renderOrderArrow(GuiGraphicsExtractor gui, GuiTheme theme, int x, int y,
                                         boolean up, boolean enabled, boolean hovered) {
        String sprite = !enabled
                ? "toggle_disabled"
                : (hovered ? "toggle_visible_hover" : "toggle_visible");
        theme.draw(gui, sprite, x, y, ARROW_BTN_W, PILL_HEIGHT);
        int color = theme.color(enabled ? ThemeColor.TOGGLE_VISIBLE_TEXT : ThemeColor.BADGE_MUTED_TEXT);
        int cx = x + ARROW_BTN_W / 2;
        int cy = y + PILL_HEIGHT / 2;
        if (up) {
            gui.fill(cx, cy - 1, cx + 1, cy, color);
            gui.fill(cx - 1, cy, cx + 2, cy + 1, color);
            gui.fill(cx - 2, cy + 1, cx + 3, cy + 2, color);
        } else {
            gui.fill(cx - 2, cy - 1, cx + 3, cy, color);
            gui.fill(cx - 1, cy, cx + 2, cy + 1, color);
            gui.fill(cx, cy + 1, cx + 1, cy + 2, color);
        }
    }

    private void renderUnknownRow(GuiGraphicsExtractor gui, GuiTheme theme, Row r, int x, int y, int w, boolean hovered) {
        theme.draw(gui, "row_muted", x, y, w, SettingsLayoutMath.ROW_HEIGHT);
        theme.draw(gui, "slot", x + 1, y, 18, 18);
        gui.item(PLACEHOLDER_ICON, x + 2, y + 1);

        String shortId = r.uuid != null ? r.uuid.toString().substring(0, 8) : "????????";
        int badgeW = Math.max(44, this.font.width(shortId) + 8);
        int badgeX = x + w - 2 - badgeW;
        int badgeY = y + 2;
        theme.draw(gui, "toggle_disabled", badgeX, badgeY, badgeW, PILL_HEIGHT);
        int idX = badgeX + (badgeW - this.font.width(shortId)) / 2;
        gui.text(this.font, shortId, idX, badgeY + 3,
                theme.color(ThemeColor.UUID_TEXT), theme.rowTextShadow());

        int nameX = x + 22;
        int maxNameW = Math.max(16, badgeX - 4 - nameX);
        gui.text(this.font, truncate(r.label, maxNameW), nameX, y + 5,
                theme.color(ThemeColor.ROW_TEXT_UNKNOWN), theme.rowTextShadow());

        if (hovered && r.uuid != null) {
            pendingTooltip = List.of(r.label, Component.literal(r.uuid.toString()));
        }
    }

    private void renderScrollbar(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        GuiTheme theme = GuiTheme.get();
        theme.draw(gui, "scroll_track", scrollTrackX, scrollTrackY, scrollTrackW, scrollTrackH);

        int maxScroll = maxScrollOffset();
        int trackInnerY = scrollTrackY + 1;
        int trackInnerH = scrollTrackH - 2;
        int thumbX = scrollTrackX + 1;
        int thumbY = SettingsLayoutMath.computeThumbY(trackInnerY, trackInnerH, scrollOffset, maxScroll);

        boolean thumbHovered = maxScroll > 0 && (draggingScrollbar
                || (mouseX >= thumbX && mouseX < thumbX + SettingsLayoutMath.THUMB_WIDTH
                && mouseY >= thumbY && mouseY < thumbY + SettingsLayoutMath.THUMB_HEIGHT));
        String sprite = maxScroll <= 0
                ? "scroller_disabled"
                : (thumbHovered ? "scroller_hover" : "scroller");
        theme.drawNatural(gui, sprite, thumbX, thumbY);
    }

    private void renderPendingTooltip(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        if (pendingTooltip == null || pendingTooltip.isEmpty()) {
            return;
        }
        int maxWidth = Math.max(100, Math.min(220, this.width - 24));
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component line : pendingTooltip) {
            lines.addAll(this.font.split(line, maxWidth));
        }
        gui.setTooltipForNextFrame(this.font, lines, mouseX, mouseY);
    }

    private FormattedCharSequence truncate(Component text, int maxWidth) {
        if (maxWidth <= 8) {
            return FormattedCharSequence.EMPTY;
        }
        if (this.font.width(text) <= maxWidth) {
            return text.getVisualOrderText();
        }
        FormattedText cut = this.font.substrByWidth(text, Math.max(0, maxWidth - this.font.width("...")));
        return Language.getInstance().getVisualOrder(
                FormattedText.composite(cut, FormattedText.of("...", text.getStyle())));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (event.button() == 0) {
            if (mouseX >= scrollTrackX && mouseX < scrollTrackX + scrollTrackW
                    && mouseY >= scrollTrackY && mouseY < scrollTrackY + scrollTrackH) {
                int maxScroll = maxScrollOffset();
                if (maxScroll > 0) {
                    int trackInnerY = scrollTrackY + 1;
                    int trackInnerH = scrollTrackH - 2;
                    int thumbY = SettingsLayoutMath.computeThumbY(trackInnerY, trackInnerH, scrollOffset, maxScroll);
                    if (mouseY >= thumbY && mouseY < thumbY + SettingsLayoutMath.THUMB_HEIGHT) {
                        scrollbarGrabOffsetY = (int) mouseY - thumbY;
                    } else {
                        scrollbarGrabOffsetY = SettingsLayoutMath.THUMB_HEIGHT / 2;
                        scrollOffset = SettingsLayoutMath.computeScrollOffsetFromDrag(
                                mouseY, scrollbarGrabOffsetY, trackInnerY, trackInnerH, maxScroll);
                    }
                    draggingScrollbar = true;
                }
                return true;
            }

            int drawn = 0;
            for (int i = scrollOffset; i < rows.size() && drawn < visibleRows; i++) {
                Row r = rows.get(i);
                int y = listY + drawn * SettingsLayoutMath.ROW_HEIGHT;
                if (mouseY >= y && mouseY < y + SettingsLayoutMath.ROW_HEIGHT
                        && mouseX >= listX && mouseX < listX + listW) {
                    handleRowClick(r, y, mouseX, mouseY);
                    return true;
                }
                drawn++;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() == 0 && draggingScrollbar) {
            int maxScroll = maxScrollOffset();
            scrollOffset = SettingsLayoutMath.computeScrollOffsetFromDrag(
                    event.y(), scrollbarGrabOffsetY, scrollTrackY + 1, scrollTrackH - 2, maxScroll);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && draggingScrollbar) {
            draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= wellX && mouseX < scrollTrackX + scrollTrackW
                && mouseY >= wellY && mouseY < wellY + wellH) {
            scrollOffset -= (int) Math.signum(scrollY);
            clampScroll();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == 256) {
            back();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        back();
    }

    private void handleRowClick(Row r, int rowY, double mouseX, double mouseY) {
        if (r.kind != RowKind.CARRIED || r.uuid == null) {
            return;
        }
        CarriedRowLayout layout = layoutCarriedRow(r, listX, listW);
        int pillY = rowY + 2;
        if (layout.showArrows() && mouseY >= pillY && mouseY < pillY + PILL_HEIGHT) {
            boolean shift = Minecraft.getInstance().hasShiftDown();
            if (mouseX >= layout.upX() && mouseX < layout.upX() + ARROW_BTN_W) {
                if (r.canMoveUp) {
                    int delta = shift ? -identifiedOrderedIds.size() : -1;
                    moveCarriedRow(r.uuid, delta);
                }
                return;
            }
            if (mouseX >= layout.downX() && mouseX < layout.downX() + ARROW_BTN_W) {
                if (r.canMoveDown) {
                    int delta = shift ? identifiedOrderedIds.size() : +1;
                    moveCarriedRow(r.uuid, delta);
                }
                return;
            }
        }
        playClickSound();
        BackpackTabPreferences.setHidden(r.uuid, !r.hidden);
        HostManager.requestRefresh();
        refreshScreenAfterMutation();
    }

    private void moveCarriedRow(UUID id, int delta) {
        playClickSound();
        if (BackpackTabPreferences.moveWithinVisible(id, delta, identifiedOrderedIds)) {
            HostManager.requestRefresh();
            refreshScreenAfterMutation();
        }
    }

    private static void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private void back() {
        BackpackCatalogService.invalidate();
        Minecraft mc = Minecraft.getInstance();
        if (returnBackpack != null && BackpackOpenCoordinator.openBackpack(returnBackpack)) {
            return;
        }
        if (parent instanceof BackpackScreen || parentWasNonInventoryContainer) {
            mc.gui.setScreen(mc.player != null ? new InventoryScreen(mc.player) : null);
            return;
        }
        mc.gui.setScreen(parent);
    }

    private int maxScrollOffset() {
        return Math.max(0, rows.size() - visibleRows);
    }

    private void clampScroll() {
        int max = maxScrollOffset();
        if (scrollOffset < 0) scrollOffset = 0;
        if (scrollOffset > max) scrollOffset = max;
    }

    private void expireConfirmIfStale() {
        if (pendingAction == PendingAction.NONE) return;
        if (System.currentTimeMillis() - pendingConfirmAt > CONFIRM_WINDOW_MS) {
            clearPendingConfirm();
        }
    }

    private record CarriedRowLayout(
            int pillX, int pillW, Component pillLabel,
            boolean showArrows, int upX, int downX,
            int nameX, int maxNameW) {}

    private enum RowKind { HEADER, CARRIED, UNKNOWN, EMPTY }

    private static final class Row {
        final RowKind kind;
        final Component label;
        final BackpackEntry entry;
        final UUID uuid;
        final boolean hidden;
        final boolean capped;
        final boolean canMoveUp;
        final boolean canMoveDown;

        private Row(RowKind kind, Component label, BackpackEntry entry, UUID uuid,
                    boolean hidden, boolean capped, boolean canMoveUp, boolean canMoveDown) {
            this.kind = kind;
            this.label = label;
            this.entry = entry;
            this.uuid = uuid;
            this.hidden = hidden;
            this.capped = capped;
            this.canMoveUp = canMoveUp;
            this.canMoveDown = canMoveDown;
        }

        static Row header(Component c) {
            return new Row(RowKind.HEADER, c, null, null, false, false, false, false);
        }

        static Row carried(BackpackEntry entry, UUID id, boolean hidden, boolean capped,
                           boolean canMoveUp, boolean canMoveDown) {
            return new Row(RowKind.CARRIED, entry.displayName(), entry, id,
                    hidden, capped, canMoveUp, canMoveDown);
        }

        static Row unknown(UUID id) {
            return new Row(RowKind.UNKNOWN,
                    Component.translatable("gui.sophisticatedtab.settings.unknownBackpack"),
                    null, id, false, false, false, false);
        }

        static Row empty() {
            return new Row(RowKind.EMPTY,
                    Component.translatable("gui.sophisticatedtab.settings.empty"),
                    null, null, false, false, false, false);
        }
    }
}
