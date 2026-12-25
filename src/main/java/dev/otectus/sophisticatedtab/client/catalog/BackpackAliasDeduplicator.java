package dev.otectus.sophisticatedtab.client.catalog;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Collapses duplicate observations of the exact same physical backpack slot
 * exposed through multiple inventory handlers (such as Accessories and Curios
 * when Accessories Compatibility Layer bridges them).
 *
 * <p>Never collapses two genuinely distinct physical slots, even when they hold
 * visually identical uninitialized backpacks or linked endpoints sharing the
 * same {@code contentsUuid}.
 */
public final class BackpackAliasDeduplicator {

    private static final String HANDLER_ACCESSORIES = "accessories";
    private static final String HANDLER_CURIOS = "curios";

    private BackpackAliasDeduplicator() {}

    public record Observation<T>(
            Object stackToken,
            BackpackTarget target,
            Optional<UUID> contentsUuid,
            Optional<UUID> endpointUuid,
            int itemSignature,
            T payload) {

        public Observation {
            contentsUuid = contentsUuid == null ? Optional.empty() : contentsUuid;
            endpointUuid = endpointUuid == null ? Optional.empty() : endpointUuid;
        }
    }

    public record Deduplicated<T>(
            Observation<T> primary,
            Set<BackpackTarget> aliasedTargets,
            int discoveryIndex) {}

    private static final class Group<T> {
        Observation<T> primary;
        final LinkedHashSet<BackpackTarget> targets = new LinkedHashSet<>();
        final int discoveryIndex;

        Group(Observation<T> initial, int discoveryIndex) {
            this.primary = initial;
            this.targets.add(initial.target());
            this.discoveryIndex = discoveryIndex;
        }

        void merge(Observation<T> duplicate) {
            targets.add(duplicate.target());
            if (shouldPreferAsPrimary(duplicate, primary)) {
                primary = duplicate;
            }
        }
    }

    public static <T> List<Deduplicated<T>> deduplicate(
            List<Observation<T>> observations,
            boolean curiosAccessoriesBridgeActive) {
        if (observations == null || observations.isEmpty()) {
            return List.of();
        }

        List<Group<T>> groups = new ArrayList<>(observations.size());
        IdentityHashMap<Object, Integer> byStackInstance = new IdentityHashMap<>();

        for (Observation<T> obs : observations) {
            int matchedGroup = findMatchingGroup(obs, groups, byStackInstance, curiosAccessoriesBridgeActive);
            if (matchedGroup >= 0) {
                groups.get(matchedGroup).merge(obs);
                if (obs.stackToken() != null) {
                    byStackInstance.putIfAbsent(obs.stackToken(), matchedGroup);
                }
            } else {
                int index = groups.size();
                groups.add(new Group<>(obs, index));
                if (obs.stackToken() != null) {
                    byStackInstance.putIfAbsent(obs.stackToken(), index);
                }
            }
        }

        List<Deduplicated<T>> out = new ArrayList<>(groups.size());
        for (Group<T> group : groups) {
            out.add(new Deduplicated<>(group.primary, Set.copyOf(group.targets), group.discoveryIndex));
        }
        return List.copyOf(out);
    }

    private static <T> int findMatchingGroup(
            Observation<T> obs,
            List<Group<T>> groups,
            IdentityHashMap<Object, Integer> byStackInstance,
            boolean curiosAccessoriesBridgeActive) {
        // 1. Exact same live ItemStack instance across two handlers -> same physical slot.
        if (obs.stackToken() != null) {
            Integer instanceGroup = byStackInstance.get(obs.stackToken());
            if (instanceGroup != null) {
                return instanceGroup;
            }
        }

        for (int i = 0; i < groups.size(); i++) {
            Group<T> group = groups.get(i);
            // 2. Exact same (handlerName, identifier, slot) route.
            if (group.targets.contains(obs.target())) {
                return i;
            }
            // 3. Verifiable Curios <-> Accessories bridge slot mapping when ACL is active.
            if (curiosAccessoriesBridgeActive && isBridgedAlias(group.primary, obs)) {
                return i;
            }
        }
        return -1;
    }

    private static <T> boolean isBridgedAlias(Observation<T> a, Observation<T> b) {
        String hA = a.target().handlerName().toLowerCase(Locale.ROOT);
        String hB = b.target().handlerName().toLowerCase(Locale.ROOT);
        boolean oppositeBridgeHandlers =
                (HANDLER_ACCESSORIES.equals(hA) && HANDLER_CURIOS.equals(hB))
                        || (HANDLER_CURIOS.equals(hA) && HANDLER_ACCESSORIES.equals(hB));
        if (!oppositeBridgeHandlers) {
            return false;
        }
        if (a.target().slot() != b.target().slot()) {
            return false;
        }
        if (!bridgeIdentifierMatches(a.target().identifier(), b.target().identifier())) {
            return false;
        }
        return sameUnderlyingIdentityOrSignature(a, b);
    }

    private static boolean bridgeIdentifierMatches(String idA, String idB) {
        String a = canonicalBridgeSlot(normalizeSlotIdentifier(idA));
        String b = canonicalBridgeSlot(normalizeSlotIdentifier(idB));
        return !a.isEmpty() && a.equals(b);
    }

    private static String canonicalBridgeSlot(String normalized) {
        return switch (normalized) {
            case "body" -> "cape";
            case "head" -> "hat";
            case "hands" -> "hand";
            case "bracelet" -> "wrist";
            case "curio" -> "any";
            default -> normalized;
        };
    }

    private static String normalizeSlotIdentifier(String raw) {
        if (raw == null) {
            return "";
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        if (colon >= 0 && colon + 1 < lower.length()) {
            lower = lower.substring(colon + 1);
        }
        return lower;
    }

    private static <T> boolean sameUnderlyingIdentityOrSignature(Observation<T> a, Observation<T> b) {
        if (a.endpointUuid().isPresent() || b.endpointUuid().isPresent()) {
            return a.endpointUuid().isPresent() && a.endpointUuid().equals(b.endpointUuid());
        }
        if (a.contentsUuid().isPresent() || b.contentsUuid().isPresent()) {
            return a.contentsUuid().isPresent() && a.contentsUuid().equals(b.contentsUuid());
        }
        return a.itemSignature() == b.itemSignature();
    }

    private static <T> boolean shouldPreferAsPrimary(Observation<T> candidate, Observation<T> current) {
        String candidateHandler = candidate.target().handlerName().toLowerCase(Locale.ROOT);
        String currentHandler = current.target().handlerName().toLowerCase(Locale.ROOT);
        return HANDLER_ACCESSORIES.equals(candidateHandler) && HANDLER_CURIOS.equals(currentHandler);
    }
}
