package dev.otectus.sophisticatedtab.client.util;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.catalog.CatalogOrdering;
import dev.otectus.sophisticatedtab.client.catalog.Identified;
import dev.otectus.sophisticatedtab.client.prefs.PreferenceProfile;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TabDragBoundaryTest {
    private record Entry(Optional<UUID> uuid, int discoveryIndex) implements Identified {}

    @Test
    void pageTwoDragMapsPageSlotToGlobalVisibleAndIdentifiedBoundaries() {
        List<Integer> page2Indices = List.of(6, 7, 8, 9);
        assertEquals(6, OrderMath.visibleBoundaryForPage(page2Indices, 0));
        assertEquals(8, OrderMath.visibleBoundaryForPage(page2Indices, 2));
        assertEquals(10, OrderMath.visibleBoundaryForPage(page2Indices, 4));

        var strip = List.of(
                new Entry(Optional.of(new UUID(0, 0)), 0),
                new Entry(Optional.empty(), 1),
                new Entry(Optional.of(new UUID(0, 1)), 2),
                new Entry(Optional.of(new UUID(0, 2)), 3),
                new Entry(Optional.of(new UUID(0, 3)), 4),
                new Entry(Optional.of(new UUID(0, 4)), 5),
                new Entry(Optional.of(new UUID(0, 6)), 6),
                new Entry(Optional.of(new UUID(0, 7)), 7),
                new Entry(Optional.of(new UUID(0, 8)), 8),
                new Entry(Optional.of(new UUID(0, 9)), 9));

        int visibleBoundary = OrderMath.visibleBoundaryForPage(page2Indices, 4);
        int identifiedBoundary = CatalogOrdering.toIdentifiedBoundary(strip, visibleBoundary);
        assertEquals(9, identifiedBoundary);

        var moved = PreferenceProfile.EMPTY.reorderVisible(
                new UUID(0, 6), identifiedBoundary, CatalogOrdering.identifiedIds(strip));
        assertEquals(new UUID(0, 6), moved.order().get(moved.order().size() - 1));
    }

    @Test
    void rightToLeftPageDragMapsDescendingVisualSlotsToLogicalBoundaries() {
        // Logical [A(0), B(1), C(2)] rendered right-to-left as visual left-to-right [C(2), B(1), A(0)].
        List<Integer> rtlPage = List.of(2, 1, 0);
        // Dropping at visual left (boundary 0, left of C) moves A(0) after C(2) -> logical [B, C, A].
        int leftEdge = OrderMath.visibleBoundaryForVisualPage(rtlPage, 0, true);
        assertEquals(3, leftEdge);
        assertEquals(List.of("B", "C", "A"), OrderMath.moveToBoundary(List.of("A", "B", "C"), 0, leftEdge));

        // Dropping at visual boundary 2 (between B and A) puts C(2) between A and B -> logical [A, C, B].
        int betweenBAndA = OrderMath.visibleBoundaryForVisualPage(rtlPage, 2, true);
        assertEquals(1, betweenBAndA);
        assertEquals(List.of("A", "C", "B"), OrderMath.moveToBoundary(List.of("A", "B", "C"), 2, betweenBAndA));

        // Dropping at visual right (boundary 3, right of A) inserts at logical index 0.
        int rightEdge = OrderMath.visibleBoundaryForVisualPage(rtlPage, 3, true);
        assertEquals(0, rightEdge);
        assertEquals(List.of("C", "A", "B"), OrderMath.moveToBoundary(List.of("A", "B", "C"), 2, rightEdge));

        // Page 2 RTL [9, 8, 7, 6]: visual left (0) -> 10, visual right (4) -> 6.
        assertEquals(10, OrderMath.visibleBoundaryForVisualPage(List.of(9, 8, 7, 6), 0, true));
        assertEquals(6, OrderMath.visibleBoundaryForVisualPage(List.of(9, 8, 7, 6), 4, true));
    }
}
