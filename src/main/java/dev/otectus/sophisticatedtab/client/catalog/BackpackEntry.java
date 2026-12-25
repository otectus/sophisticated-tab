package dev.otectus.sophisticatedtab.client.catalog;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * An immutable snapshot of one physical backpack carried by the player.
 *
 * <p>Physical identity ({@link #endpointUuid} for linked backpacks, else non-ambiguous
 * {@link #rawUuid}) is kept distinct from shared contents identity and from the open route
 * ({@link #target} + {@link #aliasedTargets}).
 */
public record BackpackEntry(
        BackpackTarget target,
        Set<BackpackTarget> aliasedTargets,
        Optional<UUID> rawUuid,
        Optional<UUID> endpointUuid,
        boolean ambiguous,
        ItemStack icon,
        Component displayName,
        int discoveryIndex,
        StorageLayout layout,
        int itemSignature,
        int visualHash) implements BackpackCandidate {

    public BackpackEntry {
        aliasedTargets = aliasedTargets == null || aliasedTargets.isEmpty()
                ? Set.of(target)
                : Set.copyOf(aliasedTargets);
        rawUuid = rawUuid == null ? Optional.empty() : rawUuid;
        endpointUuid = endpointUuid == null ? Optional.empty() : endpointUuid;
        layout = layout == null ? StorageLayout.NONE : layout;
    }

    /** Backwards-compatible constructor for tests and non-linked callers. */
    public BackpackEntry(
            BackpackTarget target,
            Optional<UUID> rawUuid,
            boolean ambiguous,
            ItemStack icon,
            Component displayName,
            int discoveryIndex,
            StorageLayout layout) {
        this(target, Set.of(target), rawUuid, Optional.empty(), ambiguous, icon, displayName,
                discoveryIndex, layout, 0, 0);
    }

    /**
     * The stable identity preferences may be stored against.
     *
     * <p>Linked endpoints return their per-endpoint physical UUID so hiding or
     * reordering one endpoint never affects another endpoint sharing the same
     * linked contents UUID.
     */
    @Override
    public Optional<UUID> uuid() {
        if (ambiguous) {
            return Optional.empty();
        }
        if (endpointUuid.isPresent()) {
            return endpointUuid;
        }
        return rawUuid;
    }

    public boolean isIdentified() {
        return uuid().isPresent();
    }

    public boolean isUnassigned() {
        return rawUuid.isEmpty() && endpointUuid.isEmpty();
    }

    public boolean isLinkedEndpoint() {
        return endpointUuid.isPresent();
    }

    public boolean matchesTarget(BackpackTarget candidate) {
        return candidate != null && (target.equals(candidate) || aliasedTargets.contains(candidate));
    }

    public BackpackEntry markAmbiguous() {
        return ambiguous ? this : new BackpackEntry(
                target, aliasedTargets, rawUuid, endpointUuid, true,
                icon, displayName, discoveryIndex, layout, itemSignature, visualHash);
    }
}
