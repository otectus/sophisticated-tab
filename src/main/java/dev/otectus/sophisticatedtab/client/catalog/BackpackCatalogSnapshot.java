package dev.otectus.sophisticatedtab.client.catalog;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * One coherent view of the player's backpacks, shared by every consumer during a
 * refresh epoch.
 *
 * <p>Before this existed, each of the eight tab instances independently walked
 * every inventory handler, resolved a capability per stack, copied each
 * {@code ItemStack}, resolved the preference scope and sorted the result — once
 * per {@code isEnabled}, once per {@code render}, once per {@code getTooltip}.
 * Now discovery runs once and everything reads the same object, so tab count no
 * longer multiplies the work.
 *
 * @param generation         increments on every discovery scan
 * @param preferenceRevision the preference revision this projection was built from
 * @param discovered         everything found, in provider order
 * @param orderedVisible     all non-hidden backpacks in strip order before the tab cap
 * @param visible            what the strip should show, after hiding, ordering, and tab cap
 * @param hidden             carried backpacks the user has hidden
 * @param byUuid             lookup by identity, excluding ambiguous entries
 * @param duplicateUuids     identities reported by more than one carried backpack
 */
public record BackpackCatalogSnapshot(
        long generation,
        long preferenceRevision,
        List<BackpackEntry> discovered,
        List<BackpackEntry> orderedVisible,
        List<BackpackEntry> visible,
        List<BackpackEntry> hidden,
        Map<UUID, BackpackEntry> byUuid,
        Set<UUID> duplicateUuids) {

    public static final BackpackCatalogSnapshot EMPTY = new BackpackCatalogSnapshot(
            0L, 0L, List.of(), List.of(), List.of(), List.of(), Map.of(), Set.of());

    public BackpackCatalogSnapshot {
        discovered = discovered == null ? List.of() : List.copyOf(discovered);
        orderedVisible = orderedVisible == null ? List.of() : List.copyOf(orderedVisible);
        visible = visible == null ? List.of() : List.copyOf(visible);
        hidden = hidden == null ? List.of() : List.copyOf(hidden);
        byUuid = byUuid == null ? Map.of() : Map.copyOf(byUuid);
        duplicateUuids = duplicateUuids == null ? Set.of() : Set.copyOf(duplicateUuids);
    }

    /** Builds the lookup map from a discovery list, skipping ambiguous entries. */
    public static Map<UUID, BackpackEntry> indexBy(List<BackpackEntry> entries) {
        LinkedHashMap<UUID, BackpackEntry> index = new LinkedHashMap<>();
        for (BackpackEntry entry : entries) {
            entry.uuid().ifPresent(id -> index.putIfAbsent(id, entry));
        }
        return index;
    }

    public boolean isEmpty() {
        return discovered.isEmpty();
    }

    public int visibleCount() {
        return visible.size();
    }

    public int overflowCount() {
        return Math.max(0, orderedVisible.size() - visible.size());
    }

    public Optional<BackpackEntry> visibleAt(int index) {
        if (index < 0 || index >= visible.size()) {
            return Optional.empty();
        }
        return Optional.of(visible.get(index));
    }

    public Optional<BackpackEntry> byId(UUID id) {
        return id == null ? Optional.empty() : Optional.ofNullable(byUuid.get(id));
    }

    /** Visible ids currently on the strip that preferences can be keyed on, in strip order. */
    public List<UUID> identifiedVisibleIds() {
        return CatalogOrdering.identifiedIds(visible);
    }

    /** All non-hidden carried ids (including capped overflow) in strip order. */
    public List<UUID> identifiedOrderedVisibleIds() {
        return CatalogOrdering.identifiedIds(orderedVisible);
    }

    public boolean hasDuplicateIdentities() {
        return !duplicateUuids.isEmpty();
    }

    /** The layout the first visible backpack would produce, for tab-strip sizing. */
    public StorageLayout primaryLayout() {
        return visible.isEmpty() ? StorageLayout.NONE : visible.get(0).layout();
    }
}
