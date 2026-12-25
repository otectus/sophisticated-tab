package dev.otectus.sophisticatedtab.client.catalog;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.prefs.PreferenceProfile;

/**
 * Turns "what the player is carrying" into "what the tab strip should show",
 * applying the hide filter and the user's explicit order.
 *
 * <p>Three buckets, in this order:
 * <ol>
 *   <li>backpacks the user has explicitly ranked, in rank order;</li>
 *   <li>identified backpacks the user has never ranked, in discovery order;</li>
 *   <li>backpacks with no usable identity, in discovery order.</li>
 * </ol>
 *
 * <p>Unranked entries deliberately sort after ranked ones rather than being
 * appended to the persisted order: picking a backpack up should not silently
 * rewrite the saved layout, and the user's arrangement of the backpacks they do
 * care about must stay intact when an unfamiliar one appears.
 *
 * <p>Ranks come from {@link PreferenceProfile#rankOf(UUID)}, which is a
 * precomputed map lookup. The previous comparator called {@code List.indexOf}
 * twice per comparison, so sorting eight tabs performed on the order of a
 * hundred linear scans — once per tab, per frame.
 */
public final class CatalogOrdering {

    private CatalogOrdering() {}

    /**
     * @param discovered raw discovery output, in provider order
     * @param profile    the active preferences
     * @return a new list containing the entries that should be shown, ordered
     */
    public static <T extends Identified> List<T> project(List<T> discovered, PreferenceProfile profile) {
        if (discovered == null || discovered.isEmpty()) {
            return List.of();
        }
        PreferenceProfile prefs = profile == null ? PreferenceProfile.EMPTY : profile;

        List<T> filtered = new ArrayList<>(discovered.size());
        for (T entry : discovered) {
            Optional<UUID> id = entry.uuid();
            if (id.isPresent() && prefs.isHidden(id.get())) {
                continue;
            }
            filtered.add(entry);
        }
        filtered.sort(comparator(prefs));
        return List.copyOf(filtered);
    }

    /**
     * Applies the user's {@code maxBackpackTabs} cap to an already-ordered visible
     * list. {@code maxBackpackTabs <= 0} means uncapped (show all).
     */
    public static <T extends Identified> List<T> applyTabCap(List<T> orderedVisible, int maxBackpackTabs) {
        if (orderedVisible == null || orderedVisible.isEmpty()) {
            return List.of();
        }
        if (maxBackpackTabs <= 0 || maxBackpackTabs >= orderedVisible.size()) {
            return List.copyOf(orderedVisible);
        }
        return List.copyOf(orderedVisible.subList(0, maxBackpackTabs));
    }

    /** Everything that is hidden by preference but currently carried. */
    public static <T extends Identified> List<T> hiddenOf(List<T> discovered, PreferenceProfile profile) {
        if (discovered == null || discovered.isEmpty() || profile == null) {
            return List.of();
        }
        List<T> hidden = new ArrayList<>();
        for (T entry : discovered) {
            Optional<UUID> id = entry.uuid();
            if (id.isPresent() && profile.isHidden(id.get())) {
                hidden.add(entry);
            }
        }
        return List.copyOf(hidden);
    }

    public static Comparator<Identified> comparator(PreferenceProfile prefs) {
        return Comparator
                .comparingInt((Identified e) -> bucket(e, prefs))
                .thenComparingInt(e -> rank(e, prefs))
                .thenComparingInt(Identified::discoveryIndex);
    }

    private static int bucket(Identified entry, PreferenceProfile prefs) {
        Optional<UUID> id = entry.uuid();
        if (id.isEmpty()) {
            return 2;
        }
        return prefs.isRanked(id.get()) ? 0 : 1;
    }

    private static int rank(Identified entry, PreferenceProfile prefs) {
        return entry.uuid().map(prefs::rankOf).orElse(Integer.MAX_VALUE);
    }

    /**
     * The subset of {@code entries} that carries a usable identity, in the same
     * order. This is what the drag and move operations persist against — passing
     * a UUID-less tab's position straight through was how a {@code null} used to
     * reach the preference list.
     */
    public static List<UUID> identifiedIds(List<? extends Identified> entries) {
        if (entries == null || entries.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = new ArrayList<>(entries.size());
        for (Identified entry : entries) {
            entry.uuid().ifPresent(ids::add);
        }
        return List.copyOf(ids);
    }

    /**
     * Converts a drop boundary expressed over the <em>visible</em> strip (which
     * may contain UUID-less tabs) into a boundary over the identified-only list
     * that preferences are stored in.
     *
     * <p>Without this translation, dragging past a UUID-less tab moved the
     * dragged backpack one place too far, because the visible strip and the
     * persisted list disagree about how many elements precede the drop point.
     *
     * @param visible        the visible strip at press time
     * @param visualBoundary boundary in {@code 0..visible.size()}
     * @return boundary in {@code 0..identifiedCount}
     */
    public static int toIdentifiedBoundary(List<? extends Identified> visible, int visualBoundary) {
        if (visible == null || visible.isEmpty()) {
            return 0;
        }
        int clamped = Math.max(0, Math.min(visible.size(), visualBoundary));
        int identifiedBefore = 0;
        for (int i = 0; i < clamped; i++) {
            if (visible.get(i).uuid().isPresent()) {
                identifiedBefore++;
            }
        }
        return identifiedBefore;
    }
}
