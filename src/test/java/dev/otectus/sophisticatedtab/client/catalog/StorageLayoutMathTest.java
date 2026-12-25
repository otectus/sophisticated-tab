package dev.otectus.sophisticatedtab.client.catalog;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.prefs.PreferenceProfile;
import dev.otectus.sophisticatedtab.client.prefs.PreferenceState;
import dev.otectus.sophisticatedtab.client.util.OrderMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StorageLayoutMathTest {

    private record Entry(Optional<UUID> uuid, int discoveryIndex) implements Identified {}

    @Test
    void unlinkedBackpacksHonorSavedUpgradedSlotsWhileKeepingItemDefaultFloor() {
        assertEquals(27, StorageLayoutMath.resolveEffectiveSlots(27, null, false, null));
        assertEquals(81, StorageLayoutMath.resolveEffectiveSlots(27, 81, false, null));
        assertEquals(108, StorageLayoutMath.resolveEffectiveSlots(108, 27, false, null));
        assertEquals(2, StorageLayoutMath.resolveEffectiveColumnsTaken(2, false, 0));
    }

    @Test
    void linkedEndpointsHonorSharedGroupCapacityAcrossCrossTierCarriersAndUpgrades() {
        // Diamond secondary (108 default) linked to 27-slot Leather group (copied saved=27) -> 27 slots, not 108.
        assertEquals(27, StorageLayoutMath.resolveEffectiveSlots(108, 27, true, null));
        assertEquals(new StorageLayout(3, 27, 0), StorageLayoutMath.fromInventorySlots(27, 0));

        // Leather secondary (27 default, no saved tag) linked to unopened 108-slot Diamond group -> 108 slots.
        assertEquals(108, StorageLayoutMath.resolveEffectiveSlots(27, null, true, 108));
        assertEquals(new StorageLayout(9, 108, 0), StorageLayoutMath.fromInventorySlots(108, 0));

        // Live synced group slot upgrade overrides stale carrier saved slot tag.
        assertEquals(120, StorageLayoutMath.resolveEffectiveSlots(27, 81, true, 120));

        // Live synced Tank/Battery columnsTaken on linked group applies to closed secondary carriers.
        int colsTaken = StorageLayoutMath.resolveEffectiveColumnsTaken(0, true, 2);
        assertEquals(2, colsTaken);
        StorageLayout withTank = StorageLayoutMath.fromInventorySlots(108, colsTaken);
        assertEquals(new StorageLayout(9, 90, 2), withTank);
        assertEquals(12 * 18 + 14, StorageLayoutMath.width(withTank, 400));
    }

    @Test
    void narrowToWideColumnThresholdAndViewportScrollbarWidthMatchUpstream() {
        StorageLayout gold81 = StorageLayoutMath.fromInventorySlots(81, 0);
        assertEquals(new StorageLayout(9, 81, 0), gold81);
        assertEquals(9 * 18 + 14, StorageLayoutMath.width(gold81, 500));

        StorageLayout wide84 = StorageLayoutMath.fromInventorySlots(84, 0);
        assertEquals(new StorageLayout(7, 84, 0), wide84);
        assertEquals(12 * 18 + 14, StorageLayoutMath.width(wide84, 500));
        // Short viewport triggers scrollbar width delta (+6)
        assertEquals(12 * 18 + 14 + 6, StorageLayoutMath.width(wide84, 200));
    }

    @Test
    void over36CarriedBackpacksPreserveFullOrderedDiscoveryAndPageBoundedReordering() {
        List<Entry> discovered = new ArrayList<>(40);
        for (int i = 0; i < 38; i++) {
            discovered.add(new Entry(Optional.of(new UUID(77, i)), i));
        }
        List<Entry> orderedVisible = CatalogOrdering.project(discovered, PreferenceProfile.EMPTY);
        assertEquals(38, orderedVisible.size());

        // Capped host/user setting slices visible strip to 36 while Settings still sees all 38 orderedVisible.
        List<Entry> capped36 = CatalogOrdering.applyTabCap(orderedVisible, PreferenceState.MAX_BACKPACK_TAB_POOL);
        assertEquals(36, capped36.size());

        // Page-scoped drag on later page (indices 30..35) stays bounded within that page.
        List<Integer> lastPage = List.of(30, 31, 32, 33, 34, 35);
        assertEquals(30, OrderMath.visibleBoundaryForPage(lastPage, 0));
        assertEquals(36, OrderMath.visibleBoundaryForPage(lastPage, 6));
    }
}
