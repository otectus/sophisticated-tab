package dev.otectus.sophisticatedtab.client.gui;

/**
 * Pure geometry and scrollbar calculations for {@link BackpackSettingsScreen}.
 * Guarantees enough top headroom (>= 24 px) for Legendary Tabs and Mod Tabs
 * even on compact viewports (e.g. 1280x720 at GUI Scale 4 -> 320x180).
 */
public final class SettingsLayoutMath {

    public static final int TARGET_WIDTH = 312;
    public static final int MIN_WIDTH = 248;
    public static final int SCREEN_MARGIN_X = 8;

    public static final int PANEL_PADDING = 8;
    public static final int TITLE_HEIGHT = 19;
    public static final int CONTROLS_HEIGHT = 16;
    public static final int CONTROLS_GAP = 3;
    public static final int HEADER_HEIGHT = TITLE_HEIGHT + CONTROLS_HEIGHT + CONTROLS_GAP;
    public static final int ROW_HEIGHT = 18;
    public static final int WELL_BORDER = 1;
    public static final int FOOTER_HEIGHT = 34;
    public static final int TAB_SAFE_MARGIN_Y = 48;

    public static final int MIN_VISIBLE_ROWS = 3;
    public static final int MAX_VISIBLE_ROWS = 7;

    public static final int SCROLLBAR_GAP = 2;
    public static final int SCROLLBAR_TRACK_WIDTH = 14;
    public static final int THUMB_WIDTH = 12;
    public static final int THUMB_HEIGHT = 15;

    private SettingsLayoutMath() {}

    public static int computePanelWidth(int screenWidth) {
        return Math.max(MIN_WIDTH, Math.min(TARGET_WIDTH, screenWidth - SCREEN_MARGIN_X));
    }

    public static int computeVisibleRows(int screenHeight) {
        int availableWellHeight = screenHeight - TAB_SAFE_MARGIN_Y - HEADER_HEIGHT - FOOTER_HEIGHT - WELL_BORDER * 2;
        return Math.max(MIN_VISIBLE_ROWS, Math.min(MAX_VISIBLE_ROWS, availableWellHeight / ROW_HEIGHT));
    }

    public static int computePanelHeight(int screenHeight) {
        int rows = computeVisibleRows(screenHeight);
        return HEADER_HEIGHT + WELL_BORDER * 2 + rows * ROW_HEIGHT + FOOTER_HEIGHT;
    }

    public static int computeThumbY(int trackInnerY, int trackInnerHeight, int scrollOffset, int maxScroll) {
        int travel = Math.max(0, trackInnerHeight - THUMB_HEIGHT);
        if (maxScroll <= 0 || travel <= 0) {
            return trackInnerY;
        }
        int clamped = Math.max(0, Math.min(maxScroll, scrollOffset));
        return trackInnerY + Math.round((float) clamped * travel / (float) maxScroll);
    }

    public static int computeScrollOffsetFromDrag(
            double mouseY,
            int grabOffsetY,
            int trackInnerY,
            int trackInnerHeight,
            int maxScroll) {
        int travel = Math.max(0, trackInnerHeight - THUMB_HEIGHT);
        if (maxScroll <= 0 || travel <= 0) {
            return 0;
        }
        double rel = Math.max(0.0, Math.min((double) travel, mouseY - grabOffsetY - trackInnerY));
        return Math.max(0, Math.min(maxScroll, (int) Math.round(rel * maxScroll / (double) travel)));
    }
}
