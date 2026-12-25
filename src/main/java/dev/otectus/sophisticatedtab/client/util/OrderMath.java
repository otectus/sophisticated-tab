package dev.otectus.sophisticatedtab.client.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure list/geometry maths shared by the drag gesture, the context menu's
 * move actions and the preference repository. Deliberately free of any
 * Minecraft or Forge type so it can be unit-tested without booting the game.
 *
 * <h2>Boundaries versus indices</h2>
 *
 * A drop position is a <em>boundary</em> in {@code 0..n}: boundary {@code 0} is
 * left of the first element, boundary {@code n} is right of the last. That is a
 * different space from a list index, and conflating them is what produced the
 * historic off-by-one on rightward drags: after the dragged element is removed
 * from the list, every boundary to its right shifts left by one, so a boundary
 * used directly as an insertion index landed one slot short of where the drop
 * indicator was drawn. {@link #insertionIndex(int, int)} performs that
 * conversion once, in one place.
 */
public final class OrderMath {

    private OrderMath() {}

    /** A tab's horizontal extent on screen, used for boundary hit-testing. */
    public record SlotBounds(int x, int width) {}

    /**
     * Converts a cursor position into a drop boundary in {@code 0..slots.size()}.
     *
     * <p>The cursor is on the left half of slot {@code i} → boundary {@code i};
     * past the midpoint of the last slot → boundary {@code slots.size()}.
     *
     * @param slots slot bounds in visual left-to-right order
     */
    public static int boundaryFor(double mouseX, List<SlotBounds> slots) {
        if (slots == null || slots.isEmpty()) {
            return 0;
        }
        for (int i = 0; i < slots.size(); i++) {
            SlotBounds s = slots.get(i);
            double midpoint = s.x() + s.width() / 2.0;
            if (mouseX < midpoint) {
                return i;
            }
        }
        return slots.size();
    }

    /**
     * Converts a drop boundary into the index the dragged element must be
     * re-inserted at <em>after</em> it has been removed from the list.
     *
     * @param boundary    drop boundary in {@code 0..n}
     * @param sourceIndex the dragged element's index before removal
     * @return insertion index in {@code 0..n-1}
     */
    public static int insertionIndex(int boundary, int sourceIndex) {
        return boundary > sourceIndex ? boundary - 1 : boundary;
    }

    /**
     * True when dropping at {@code boundary} cannot change the order — the two
     * boundaries adjacent to the dragged element both put it back where it was.
     */
    public static boolean isNoOpBoundary(int boundary, int sourceIndex) {
        return boundary == sourceIndex || boundary == sourceIndex + 1;
    }

    /**
     * Moves {@code list.get(sourceIndex)} to {@code boundary}, returning a new
     * list. Out-of-range inputs are clamped rather than thrown, because the
     * cursor can legitimately be dragged past either end of the strip.
     *
     * @return a new list, or a copy in the original order when the move is a no-op
     */
    public static <T> List<T> moveToBoundary(List<T> list, int sourceIndex, int boundary) {
        List<T> copy = new ArrayList<>(list);
        if (sourceIndex < 0 || sourceIndex >= copy.size()) {
            return copy;
        }
        int clampedBoundary = clamp(boundary, 0, copy.size());
        if (isNoOpBoundary(clampedBoundary, sourceIndex)) {
            return copy;
        }
        T moving = copy.remove(sourceIndex);
        copy.add(insertionIndex(clampedBoundary, sourceIndex), moving);
        return copy;
    }

    /**
     * Moves the element at {@code sourceIndex} by {@code delta} positions,
     * clamped to the list. Used by the context menu's Move Left / Move Right.
     *
     * @return a new list, or a copy in the original order when the move is a no-op
     */
    public static <T> List<T> shift(List<T> list, int sourceIndex, int delta) {
        List<T> copy = new ArrayList<>(list);
        if (sourceIndex < 0 || sourceIndex >= copy.size() || delta == 0) {
            return copy;
        }
        int target = clamp(sourceIndex + delta, 0, copy.size() - 1);
        if (target == sourceIndex) {
            return copy;
        }
        T moving = copy.remove(sourceIndex);
        copy.add(target, moving);
        return copy;
    }

    public static int visibleBoundaryForPage(List<Integer> pageIndices, int pageDropSlot) {
        if (pageIndices == null || pageIndices.isEmpty()) {
            return 0;
        }
        int clampedSlot = clamp(pageDropSlot, 0, pageIndices.size());
        if (clampedSlot >= pageIndices.size()) {
            return pageIndices.get(pageIndices.size() - 1) + 1;
        }
        return pageIndices.get(clampedSlot);
    }

    /**
     * Maps a visual left-to-right drop boundary on a possibly right-to-left rendered page
     * into the logical visible-list boundary space.
     *
     * @param visualPageIndices logical indices of tabs on this page in visual left-to-right order
     * @param visualDropSlot    drop boundary in {@code 0..visualPageIndices.size()} left-to-right
     * @param rightToLeft       true when the host renders tabs right-to-left (descending indices)
     */
    public static int visibleBoundaryForVisualPage(
            List<Integer> visualPageIndices, int visualDropSlot, boolean rightToLeft) {
        if (visualPageIndices == null || visualPageIndices.isEmpty()) {
            return 0;
        }
        if (!rightToLeft) {
            return visibleBoundaryForPage(visualPageIndices, visualDropSlot);
        }
        int n = visualPageIndices.size();
        List<Integer> ascending = new ArrayList<>(n);
        for (int i = n - 1; i >= 0; i--) {
            ascending.add(visualPageIndices.get(i));
        }
        int mirroredSlot = n - clamp(visualDropSlot, 0, n);
        return visibleBoundaryForPage(ascending, mirroredSlot);
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
