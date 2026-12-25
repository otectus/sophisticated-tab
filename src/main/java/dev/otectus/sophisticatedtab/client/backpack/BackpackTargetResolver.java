package dev.otectus.sophisticatedtab.client.backpack;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.catalog.BackpackCandidate;

/**
 * Pure click-time revalidation: confirms the requested backpack still exists,
 * follows it across slot moves when its physical identity can be verified, and
 * cancels without opening a replacement if it vanished.
 */
public final class BackpackTargetResolver {

    private BackpackTargetResolver() {}

    public static <T extends BackpackCandidate> Optional<T> resolveForOpen(
            T requested, List<T> freshEntries) {
        if (requested == null || freshEntries == null || freshEntries.isEmpty()) {
            return Optional.empty();
        }

        if (requested.endpointUuid().isPresent()) {
            UUID endpoint = requested.endpointUuid().get();
            T matched = null;
            for (T candidate : freshEntries) {
                if (candidate.endpointUuid().filter(endpoint::equals).isPresent()) {
                    if (matched != null) {
                        return findExactSlotMatch(requested, freshEntries);
                    }
                    matched = candidate;
                }
            }
            return Optional.ofNullable(matched);
        }

        Optional<UUID> id = requested.uuid();
        if (id.isPresent()) {
            UUID targetUuid = id.get();
            for (T candidate : freshEntries) {
                if (matchesAnyRoute(requested, candidate)
                        && candidate.uuid().filter(targetUuid::equals).isPresent()) {
                    return Optional.of(candidate);
                }
            }
            T uniqueMatch = null;
            for (T candidate : freshEntries) {
                if (candidate.uuid().filter(targetUuid::equals).isPresent()) {
                    if (uniqueMatch != null) {
                        return Optional.empty();
                    }
                    uniqueMatch = candidate;
                }
            }
            return Optional.ofNullable(uniqueMatch);
        }

        return findExactSlotMatch(requested, freshEntries);
    }

    private static <T extends BackpackCandidate> Optional<T> findExactSlotMatch(
            T requested, List<T> freshEntries) {
        for (T candidate : freshEntries) {
            if (matchesAnyRoute(requested, candidate)
                    && candidate.itemSignature() == requested.itemSignature()
                    && candidate.rawUuid().equals(requested.rawUuid())
                    && candidate.endpointUuid().equals(requested.endpointUuid())) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private static boolean matchesAnyRoute(BackpackCandidate a, BackpackCandidate b) {
        return a.matchesTarget(b.target()) || b.matchesTarget(a.target());
    }
}
