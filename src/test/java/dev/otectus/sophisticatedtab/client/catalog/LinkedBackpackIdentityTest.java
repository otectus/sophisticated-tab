package dev.otectus.sophisticatedtab.client.catalog;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.prefs.PreferenceProfile;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LinkedBackpackIdentityTest {
    private static final UUID SHARED_CONTENTS = new UUID(10, 1);
    private static final UUID ENDPOINT_A = new UUID(20, 1);
    private static final UUID ENDPOINT_B = new UUID(20, 2);
    private static final UUID ORDINARY = new UUID(30, 1);

    private record Candidate(
            BackpackTarget target,
            Set<BackpackTarget> aliasedTargets,
            Optional<UUID> rawUuid,
            Optional<UUID> endpointUuid,
            boolean ambiguous,
            int discoveryIndex,
            int itemSignature) implements BackpackCandidate {}

    @Test
    void linkedEndpointsUseDistinctPhysicalIdsAndKeepIndependentVisibilityAndOrder() {
        var endpointA = new Candidate(
                new BackpackTarget("main", "", 0), Set.of(),
                Optional.of(SHARED_CONTENTS), Optional.of(ENDPOINT_A), false, 0, 1);
        var endpointB = new Candidate(
                new BackpackTarget("main", "", 1), Set.of(),
                Optional.of(SHARED_CONTENTS), Optional.of(ENDPOINT_B), false, 1, 2);

        assertEquals(Optional.of(ENDPOINT_A), endpointA.uuid());
        assertEquals(Optional.of(ENDPOINT_B), endpointB.uuid());
        assertTrue(endpointA.isLinkedEndpoint());

        var hiddenA = PreferenceProfile.EMPTY.hide(ENDPOINT_A);
        var visibleAfterHide = CatalogOrdering.project(List.of(endpointA, endpointB), hiddenA);
        assertEquals(List.of(endpointB), visibleAfterHide);

        var reordered = PreferenceProfile.EMPTY.reorderVisible(ENDPOINT_B, 0, List.of(ENDPOINT_A, ENDPOINT_B));
        assertEquals(List.of(endpointB, endpointA),
                CatalogOrdering.project(List.of(endpointA, endpointB), reordered));
    }

    @Test
    void ordinaryBagRetainsContentsUuidAndNonLinkedCollisionStaysAmbiguous() {
        var ordinary = new Candidate(
                new BackpackTarget("main", "", 0), Set.of(),
                Optional.of(ORDINARY), Optional.empty(), false, 0, 1);
        assertEquals(Optional.of(ORDINARY), ordinary.uuid());
        assertFalse(ordinary.isLinkedEndpoint());

        var ambiguous = new Candidate(
                ordinary.target(), ordinary.aliasedTargets(),
                ordinary.rawUuid(), ordinary.endpointUuid(), true, 0, 1);
        assertTrue(ambiguous.uuid().isEmpty());
        assertEquals(List.of(ambiguous),
                CatalogOrdering.project(List.of(ambiguous), PreferenceProfile.EMPTY.hide(ORDINARY)));
    }
}
