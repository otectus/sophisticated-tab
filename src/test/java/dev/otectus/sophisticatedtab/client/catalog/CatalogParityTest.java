package dev.otectus.sophisticatedtab.client.catalog;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import dev.otectus.sophisticatedtab.client.prefs.PreferenceProfile;
import dev.otectus.sophisticatedtab.client.prefs.PreferenceState;
import dev.otectus.sophisticatedtab.client.util.OrderMath;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CatalogParityTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3), D = new UUID(0, 4);
    private record Entry(Optional<UUID> uuid, int discoveryIndex) implements Identified {}

    @Test void explicitOrderThenUnrankedThenUnidentifiedWithHiddenExcluded() {
        var unknown = new Entry(Optional.empty(), 0);
        var a = new Entry(Optional.of(A), 1);
        var b = new Entry(Optional.of(B), 2);
        var c = new Entry(Optional.of(C), 3);
        var d = new Entry(Optional.of(D), 4);
        var prefs = PreferenceProfile.of(List.of(C, A), Set.of(B), "");
        assertEquals(List.of(c, a, d, unknown), CatalogOrdering.project(List.of(unknown, a, b, c, d), prefs));
    }

    @Test void dragAcrossUnidentifiedBackpackUsesIdentifiedBoundary() {
        var entries = List.of(new Entry(Optional.of(A), 0), new Entry(Optional.empty(), 1), new Entry(Optional.of(B), 2));
        int boundary = CatalogOrdering.toIdentifiedBoundary(entries, 3);
        assertEquals(2, boundary);
        var moved = PreferenceProfile.EMPTY.reorderVisible(A, boundary, CatalogOrdering.identifiedIds(entries));
        assertEquals(List.of(B, A), moved.order());
    }

    @Test void draggingBothDirectionsAndAdjacentNoOpMatchDropIndicator() {
        assertEquals(List.of(B, C, A), OrderMath.moveToBoundary(List.of(A, B, C), 0, 3));
        assertEquals(List.of(C, A, B), OrderMath.moveToBoundary(List.of(A, B, C), 2, 0));
        assertEquals(List.of(A, B, C), OrderMath.moveToBoundary(List.of(A, B, C), 1, 2));
        assertEquals(List.of(A, B, C), OrderMath.moveToBoundary(List.of(A, B, C), 1, 1));
    }

    @Test void contextMoveCanRankANewBackpackAndPreservesAbsentTail() {
        var prefs = PreferenceProfile.of(List.of(D), Set.of(), "");
        var moved = prefs.moveWithinVisible(B, -1, List.of(A, B, C));
        assertEquals(List.of(B, A, C, D), moved.order());
        assertFalse(PreferenceProfile.canMoveWithinVisible(A, -1, List.of(A, B)));
    }

    @Test void tabCapSlicesOrderedVisibleAndSupportsFull36TabPool() {
        var entries = List.of(
                new Entry(Optional.of(A), 0),
                new Entry(Optional.of(B), 1),
                new Entry(Optional.of(C), 2),
                new Entry(Optional.of(D), 3));
        assertEquals(entries, CatalogOrdering.applyTabCap(entries, 0));
        assertEquals(entries.subList(0, 2), CatalogOrdering.applyTabCap(entries, 2));
        assertEquals(entries, CatalogOrdering.applyTabCap(entries, 10));

        assertEquals(36, PreferenceState.MAX_BACKPACK_TAB_POOL);
        assertEquals(20, PreferenceState.EMPTY.withMaxBackpackTabs(20).maxBackpackTabs());
        assertEquals(36, PreferenceState.EMPTY.withMaxBackpackTabs(99).maxBackpackTabs());
        assertEquals(0, PreferenceState.EMPTY.withMaxBackpackTabs(-3).maxBackpackTabs());
    }
}
