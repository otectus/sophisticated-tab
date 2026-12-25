package dev.otectus.sophisticatedtab.client.backpack;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.catalog.BackpackCandidate;
import dev.otectus.sophisticatedtab.client.catalog.BackpackTarget;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BackpackTargetResolverTest {
    private static final UUID SHARED = new UUID(100, 1);
    private static final UUID EP_A = new UUID(200, 1);
    private static final UUID EP_B = new UUID(200, 2);
    private static final UUID ORD = new UUID(300, 1);
    private static final UUID OTHER = new UUID(300, 2);

    private record Candidate(
            BackpackTarget target,
            Set<BackpackTarget> aliasedTargets,
            Optional<UUID> rawUuid,
            Optional<UUID> endpointUuid,
            boolean ambiguous,
            int discoveryIndex,
            int itemSignature) implements BackpackCandidate {}

    @Test
    void movedLinkedEndpointFollowsEndpointEvenWhenSiblingTakesOldSlot() {
        var requestedA = entry("main", 0, Optional.of(SHARED), Optional.of(EP_A), 10);
        var freshBInSlot0 = entry("main", 0, Optional.of(SHARED), Optional.of(EP_B), 20);
        var freshAInSlot5 = entry("main", 5, Optional.of(SHARED), Optional.of(EP_A), 10);

        var resolved = BackpackTargetResolver.resolveForOpen(requestedA, List.of(freshBInSlot0, freshAInSlot5));
        assertTrue(resolved.isPresent());
        assertEquals(new BackpackTarget("main", "", 5), resolved.get().target());
    }

    @Test
    void movedOrdinaryBagFollowsUniqueContentsUuid() {
        var requested = entry("main", 2, Optional.of(ORD), Optional.empty(), 10);
        var moved = entry("main", 7, Optional.of(ORD), Optional.empty(), 10);
        var replacementInOldSlot = entry("main", 2, Optional.of(OTHER), Optional.empty(), 99);

        var resolved = BackpackTargetResolver.resolveForOpen(requested, List.of(replacementInOldSlot, moved));
        assertTrue(resolved.isPresent());
        assertEquals(7, resolved.get().target().slot());
    }

    @Test
    void vanishedBagCancelsWithoutOpeningReplacementInOldSlot() {
        var requested = entry("main", 2, Optional.of(ORD), Optional.empty(), 10);
        var replacement = entry("main", 2, Optional.of(OTHER), Optional.empty(), 99);

        assertTrue(BackpackTargetResolver.resolveForOpen(requested, List.of(replacement)).isEmpty());
        assertTrue(BackpackTargetResolver.resolveForOpen(requested, List.of()).isEmpty());
    }

    @Test
    void unidentifiedBagOpensOnlyWhenStillAtExactSlotWithMatchingSignature() {
        var requested = entry("main", 1, Optional.empty(), Optional.empty(), 42);
        var same = entry("main", 1, Optional.empty(), Optional.empty(), 42);
        var moved = entry("main", 2, Optional.empty(), Optional.empty(), 42);
        var swapped = entry("main", 1, Optional.empty(), Optional.empty(), 77);

        assertTrue(BackpackTargetResolver.resolveForOpen(requested, List.of(same)).isPresent());
        assertTrue(BackpackTargetResolver.resolveForOpen(requested, List.of(moved)).isEmpty());
        assertTrue(BackpackTargetResolver.resolveForOpen(requested, List.of(swapped)).isEmpty());
    }

    private static Candidate entry(String handler, int slot, Optional<UUID> raw, Optional<UUID> ep, int sig) {
        var target = new BackpackTarget(handler, "", slot);
        return new Candidate(target, Set.of(target), raw, ep, false, 0, sig);
    }
}
