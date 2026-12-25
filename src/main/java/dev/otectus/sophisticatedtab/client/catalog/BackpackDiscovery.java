package dev.otectus.sophisticatedtab.client.catalog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.backpack.BackpackInventoryAccess;
import dev.otectus.sophisticatedtab.client.backpack.LinkedStorageAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The single client-side discovery boundary talking to Sophisticated Backpacks'
 * {@code PlayerInventoryProvider}.
 */
public final class BackpackDiscovery {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/discovery");

    private BackpackDiscovery() {}

    /** Result of one provider walk, including non-linked contents-UUID collisions. */
    public record Result(List<BackpackEntry> entries, Set<UUID> duplicateUuids) {
        public static final Result EMPTY = new Result(List.of(), Set.of());
    }

    private record ObservedPayload(
            ItemStack icon,
            net.minecraft.network.chat.Component displayName,
            StorageLayout layout,
            int visualHash,
            Optional<UUID> linkedGroupId,
            boolean primaryLinkedEndpoint,
            boolean hasAuthoritativeLinkedSize) {}

    public static Result scan(Player player) {
        if (player == null) {
            return Result.EMPTY;
        }

        List<BackpackAliasDeduplicator.Observation<ObservedPayload>> observations = new ArrayList<>();
        BackpackInventoryAccess.runOnBackpacks(player, (stack, handlerName, identifier, slot) -> {
            observe(stack, handlerName, identifier, slot).ifPresent(observations::add);
            return false;
        });

        boolean bridgeActive = isCuriosAccessoriesBridgeActive();
        List<BackpackAliasDeduplicator.Deduplicated<ObservedPayload>> deduplicated =
                BackpackAliasDeduplicator.deduplicate(observations, bridgeActive);

        if (LOG.isDebugEnabled() && observations.size() != deduplicated.size()) {
            LOG.debug("Deduplicated {} backpack observations into {} physical entries (bridgeActive={}): raw={}, merged={}",
                    observations.size(),
                    deduplicated.size(),
                    bridgeActive,
                    observations.stream().map(o -> o.target().toString()).toList(),
                    deduplicated.stream().map(d -> d.primary().target() + " aliases=" + d.aliasedTargets()).toList());
        }

        Map<UUID, StorageLayout> primaryGroupLayouts = new HashMap<>();
        for (BackpackAliasDeduplicator.Deduplicated<ObservedPayload> d : deduplicated) {
            ObservedPayload payload = d.primary().payload();
            if (payload.primaryLinkedEndpoint() && payload.linkedGroupId().isPresent()
                    && payload.layout() != StorageLayout.NONE) {
                primaryGroupLayouts.putIfAbsent(payload.linkedGroupId().get(), payload.layout());
            }
        }

        List<BackpackEntry> raw = new ArrayList<>(deduplicated.size());
        for (BackpackAliasDeduplicator.Deduplicated<ObservedPayload> d : deduplicated) {
            var primary = d.primary();
            var payload = primary.payload();
            StorageLayout resolvedLayout = payload.layout();
            if (!payload.hasAuthoritativeLinkedSize() && payload.linkedGroupId().isPresent()) {
                StorageLayout groupPrimary = primaryGroupLayouts.get(payload.linkedGroupId().get());
                if (groupPrimary != null) {
                    resolvedLayout = groupPrimary;
                }
            }
            raw.add(new BackpackEntry(
                    primary.target(),
                    d.aliasedTargets(),
                    primary.contentsUuid(),
                    primary.endpointUuid(),
                    false,
                    payload.icon(),
                    payload.displayName(),
                    d.discoveryIndex(),
                    resolvedLayout,
                    primary.itemSignature(),
                    payload.visualHash()));
        }

        Set<UUID> duplicates = findDuplicatePreferenceIds(raw);
        if (duplicates.isEmpty()) {
            return new Result(List.copyOf(raw), Set.of());
        }

        List<BackpackEntry> marked = new ArrayList<>(raw.size());
        for (BackpackEntry entry : raw) {
            boolean collides = entry.uuid().map(duplicates::contains).orElse(false);
            marked.add(collides ? entry.markAmbiguous() : entry);
        }
        return new Result(List.copyOf(marked), Set.copyOf(duplicates));
    }

    private static Set<UUID> findDuplicatePreferenceIds(List<BackpackEntry> entries) {
        Set<UUID> seen = new HashSet<>();
        Set<UUID> duplicates = new LinkedHashSet<>();
        for (BackpackEntry entry : entries) {
            entry.uuid().ifPresent(id -> {
                if (!seen.add(id)) {
                    duplicates.add(id);
                }
            });
        }
        return duplicates;
    }

    private static Optional<BackpackAliasDeduplicator.Observation<ObservedPayload>> observe(
            ItemStack stack, String handlerName, String identifier, int slot) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof BackpackItem backpackItem)) {
            return Optional.empty();
        }
        IBackpackWrapper wrapper = stack.getCapability(CapabilityBackpackWrapper.BACKPACK_WRAPPER_CAPABILITY)
                .orElse(null);
        if (wrapper == null) {
            return Optional.empty();
        }

        ItemStack icon = stack.copy();
        Optional<LinkedStorageAccess.EndpointInfo> endpointInfo = LinkedStorageAccess.readEndpoint(stack);
        Optional<UUID> endpointUuid = endpointInfo.map(LinkedStorageAccess.EndpointInfo::endpointId);
        Optional<UUID> groupId = endpointInfo.map(LinkedStorageAccess.EndpointInfo::groupId);
        boolean isLinked = endpointInfo.isPresent();
        boolean isPrimaryEndpoint = endpointInfo.map(LinkedStorageAccess.EndpointInfo::primary).orElse(false);

        Optional<UUID> contentsUuid;
        StorageLayout layout;
        boolean hasAuthoritativeLinkedSize = false;
        try {
            contentsUuid = wrapper.getContentsUuid();
            Integer savedSlots = readSavedInventorySlots(stack);
            Integer syncedSlots = groupId.flatMap(LinkedStorageAccess::readSyncedInventorySlots).orElse(null);
            Integer syncedCols = groupId.flatMap(LinkedStorageAccess::readSyncedColumnsTaken).orElse(null);
            hasAuthoritativeLinkedSize = !isLinked || isPrimaryEndpoint || syncedSlots != null;
            int baseSlots = StorageLayoutMath.resolveEffectiveSlots(
                    backpackItem.getNumberOfSlots(), savedSlots, isLinked, syncedSlots);
            int columnsTaken = StorageLayoutMath.resolveEffectiveColumnsTaken(
                    wrapper.getColumnsTaken(), isLinked, syncedCols);
            layout = StorageLayoutMath.fromInventorySlots(baseSlots, columnsTaken);
        } catch (RuntimeException e) {
            contentsUuid = Optional.empty();
            layout = StorageLayout.NONE;
        }

        int tagHash = Objects.hashCode(stack.getTag());
        int itemSignature = Objects.hash(stack.getItem(), icon.getHoverName(), tagHash);
        int visualHash = Objects.hash(stack.getItem(), icon.getHoverName(), tagHash,
                endpointUuid.orElse(null), layout);

        return Optional.of(new BackpackAliasDeduplicator.Observation<>(
                stack,
                new BackpackTarget(handlerName, identifier, slot),
                contentsUuid,
                endpointUuid,
                itemSignature,
                new ObservedPayload(
                        icon,
                        icon.getHoverName(),
                        layout,
                        visualHash,
                        groupId,
                        isPrimaryEndpoint,
                        hasAuthoritativeLinkedSize)));
    }

    private static Integer readSavedInventorySlots(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("inventorySlots", Tag.TAG_INT)) {
            int saved = tag.getInt("inventorySlots");
            return saved > 0 ? saved : null;
        }
        return null;
    }

    private static boolean isCuriosAccessoriesBridgeActive() {
        try {
            ModList mods = ModList.get();
            return mods.isLoaded("accessories_compat_layer")
                    || mods.isLoaded("cclayer")
                    || mods.isLoaded("tclayer");
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static Optional<BackpackEntry> resolveTarget(Player player, BackpackTarget target) {
        if (player == null || target == null) {
            return Optional.empty();
        }
        for (BackpackEntry entry : scan(player).entries()) {
            if (entry.matchesTarget(target)) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    public static Optional<BackpackEntry> findByIdentity(Player player, UUID id) {
        if (player == null || id == null) {
            return Optional.empty();
        }
        for (BackpackEntry entry : scan(player).entries()) {
            if (entry.uuid().filter(id::equals).isPresent()) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }
}
