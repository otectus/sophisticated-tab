package dev.otectus.sophisticatedtab.client.catalog;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Pure identity and routing contract for a physical carried backpack, kept free
 * of Minecraft types so target resolution and preference-key tests run outside
 * the game classpath.
 */
public interface BackpackCandidate extends Identified {

    BackpackTarget target();

    Set<BackpackTarget> aliasedTargets();

    Optional<UUID> rawUuid();

    Optional<UUID> endpointUuid();

    boolean ambiguous();

    int itemSignature();

    @Override
    default Optional<UUID> uuid() {
        return resolvePreferenceUuid(rawUuid(), endpointUuid(), ambiguous());
    }

    default boolean isLinkedEndpoint() {
        return endpointUuid() != null && endpointUuid().isPresent();
    }

    default boolean matchesTarget(BackpackTarget candidate) {
        if (candidate == null) {
            return false;
        }
        return target().equals(candidate) || aliasedTargets().contains(candidate);
    }

    static Optional<UUID> resolvePreferenceUuid(
            Optional<UUID> rawUuid, Optional<UUID> endpointUuid, boolean ambiguous) {
        if (ambiguous) {
            return Optional.empty();
        }
        if (endpointUuid != null && endpointUuid.isPresent()) {
            return endpointUuid;
        }
        return rawUuid == null ? Optional.empty() : rawUuid;
    }
}
