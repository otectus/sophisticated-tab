package dev.otectus.sophisticatedtab.client.catalog;

/**
 * Mirrors Sophisticated Core's {@code StorageScreenBase} width/height maths so
 * Legendary Tabs can position the tab strip against a backpack screen that has
 * not been created yet.
 *
 * <p>Pure and free of Minecraft types precisely so the arithmetic — which has to
 * track an upstream implementation detail — can be pinned down by tests instead
 * of being verified by eye in-game.
 */
public final class StorageLayoutMath {

    public static final int VANILLA_INVENTORY_WIDTH = 176;
    public static final int VANILLA_INVENTORY_HEIGHT = 166;

    static final int HEIGHT_WITHOUT_STORAGE_SLOTS = 114;
    static final int SLOT_SIZE = 18;
    static final int BASE_WIDTH_PADDING = 14;
    static final int SCROLLBAR_WIDTH_DELTA = 6;
    /** Upstream switches from a 9-column to a 12-column layout above this many slots. */
    static final int NARROW_LAYOUT_SLOT_LIMIT = 81;
    static final int NARROW_COLUMNS = 9;
    static final int WIDE_COLUMNS = 12;

    private StorageLayoutMath() {}

    /**
     * Resolves effective total inventory slots (before subtracting {@code columnsTaken * rows})
     * without initializing item storage or mutating item NBT/components.
     *
     * <p>Unlinked backpacks honor {@code Math.max(savedItemSlots, itemDefaultSlots)} (matching
     * {@code BackpackWrapper.cacheNumberOfInventorySlots}). Linked endpoints belong to a shared
     * storage group whose canonical host may be either larger or smaller than the secondary
     * physical carrier tier, so synced group slots (or carried primary-host slots, else the
     * host-copied {@code savedItemSlots}) take exact precedence over {@code itemDefaultSlots}.
     */
    public static int resolveEffectiveSlots(
            int itemDefaultSlots,
            Integer savedItemSlots,
            boolean linkedEndpoint,
            Integer syncedLinkedSlots) {
        int safeDefault = Math.max(0, itemDefaultSlots);
        if (linkedEndpoint) {
            if (syncedLinkedSlots != null && syncedLinkedSlots > 0) {
                return syncedLinkedSlots;
            }
            if (savedItemSlots != null && savedItemSlots > 0) {
                return savedItemSlots;
            }
            return safeDefault;
        }
        if (savedItemSlots != null && savedItemSlots > 0) {
            return Math.max(savedItemSlots, safeDefault);
        }
        return safeDefault;
    }

    public static int resolveEffectiveColumnsTaken(
            int itemColumnsTaken,
            boolean linkedEndpoint,
            Integer syncedLinkedColumnsTaken) {
        int safeItemCols = Math.max(0, itemColumnsTaken);
        if (linkedEndpoint && syncedLinkedColumnsTaken != null && syncedLinkedColumnsTaken >= 0) {
            return syncedLinkedColumnsTaken;
        }
        return safeItemCols;
    }

    public static StorageLayout fromInventorySlots(int baseSlots, int columnsTaken) {
        int safeBase = Math.max(0, baseSlots);
        int safeColsTaken = Math.max(0, columnsTaken);
        if (safeBase <= 0) {
            return StorageLayout.NONE;
        }
        int cols = safeBase <= NARROW_LAYOUT_SLOT_LIMIT ? NARROW_COLUMNS : WIDE_COLUMNS;
        int rows = (safeBase + cols - 1) / cols;
        int totalSlots = Math.max(0, safeBase - rows * safeColsTaken);
        return rows > 0 ? new StorageLayout(rows, totalSlots, safeColsTaken) : StorageLayout.NONE;
    }

    /**
     * Rows actually drawn, given the viewport. A backpack with more rows than fit
     * on screen is scrolled, which is also what adds the scrollbar to the width.
     *
     * @param guiScaledHeight the window height in GUI-scaled pixels; non-positive
     *                        values mean "unknown", in which case no clamp applies
     */
    public static int displayableRows(int totalRows, int guiScaledHeight) {
        int safeTotal = Math.max(totalRows, 0);
        if (guiScaledHeight <= 0) {
            return safeTotal;
        }
        int viewportRows = Math.max((guiScaledHeight - HEIGHT_WITHOUT_STORAGE_SLOTS) / SLOT_SIZE, 0);
        return Math.min(viewportRows, safeTotal);
    }

    public static int width(StorageLayout layout, int guiScaledHeight) {
        if (layout == null || layout.totalRows() <= 0) {
            return VANILLA_INVENTORY_WIDTH;
        }
        int occupied = layout.totalSlots() + layout.columnsTaken() * layout.totalRows();
        int columns = occupied <= NARROW_LAYOUT_SLOT_LIMIT ? NARROW_COLUMNS : WIDE_COLUMNS;
        int width = columns * SLOT_SIZE + BASE_WIDTH_PADDING;
        if (displayableRows(layout.totalRows(), guiScaledHeight) < layout.totalRows()) {
            width += SCROLLBAR_WIDTH_DELTA;
        }
        return width;
    }

    public static int height(StorageLayout layout, int guiScaledHeight) {
        if (layout == null || layout.totalRows() <= 0) {
            return VANILLA_INVENTORY_HEIGHT;
        }
        return HEIGHT_WITHOUT_STORAGE_SLOTS + displayableRows(layout.totalRows(), guiScaledHeight) * SLOT_SIZE;
    }
}
