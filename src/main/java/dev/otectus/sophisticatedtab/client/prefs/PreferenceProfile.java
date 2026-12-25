package dev.otectus.sophisticatedtab.client.prefs;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.util.OrderMath;

/**
 * Immutable per-scope preference data: the user's explicit tab order and the set
 * of backpacks they hid.
 *
 * <p>Every transform returns a new instance, or {@code this} when nothing would
 * change. Identity comparison is therefore a correct and cheap "did this mutation
 * do anything?" test, which is what drives the revision counter and the dirty
 * flag — a no-op action must not schedule a disk write.
 *
 * <p>Invariants held by construction:
 * <ul>
 *   <li>{@code order} contains no nulls and no duplicates, first occurrence wins;</li>
 *   <li>{@code hidden} contains no nulls;</li>
 *   <li>both collections are unmodifiable, so no caller can mutate stored state
 *       behind the repository's back and desynchronise the revision counter.</li>
 * </ul>
 */
public final class PreferenceProfile {

    public static final PreferenceProfile EMPTY = new PreferenceProfile(List.of(), Set.of(), "");

    private final List<UUID> order;
    private final Set<UUID> hidden;
    private final Map<UUID, Integer> rank;
    private final String label;

    private PreferenceProfile(List<UUID> order, Set<UUID> hidden, String label) {
        this.order = order;
        this.hidden = hidden;
        this.label = label == null ? "" : label;
        Map<UUID, Integer> ranks = new HashMap<>(order.size() * 2);
        for (int i = 0; i < order.size(); i++) {
            ranks.put(order.get(i), i);
        }
        this.rank = Collections.unmodifiableMap(ranks);
    }

    /**
     * Builds a profile from arbitrary (possibly hostile) input, dropping nulls
     * and duplicates. This is the only entry point used by the JSON parser, so
     * a hand-edited or corrupt file can never introduce a null into the model —
     * the failure mode that used to surface as a {@code NullPointerException}
     * inside the save path on the client tick.
     */
    public static PreferenceProfile of(Collection<UUID> order, Collection<UUID> hidden, String label) {
        return new PreferenceProfile(normalizeOrder(order), normalizeHidden(hidden), label);
    }

    private static List<UUID> normalizeOrder(Collection<UUID> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<UUID> unique = new LinkedHashSet<>(raw.size());
        for (UUID id : raw) {
            if (id != null) {
                unique.add(id);
            }
        }
        return List.copyOf(unique);
    }

    private static Set<UUID> normalizeHidden(Collection<UUID> raw) {
        if (raw == null || raw.isEmpty()) {
            return Set.of();
        }
        LinkedHashSet<UUID> unique = new LinkedHashSet<>(raw.size());
        for (UUID id : raw) {
            if (id != null) {
                unique.add(id);
            }
        }
        return Collections.unmodifiableSet(unique);
    }

    // ----- reads --------------------------------------------------------------

    /** Explicit order, most-preferred first. Unmodifiable. */
    public List<UUID> order() {
        return order;
    }

    /** Hidden backpack ids. Unmodifiable. */
    public Set<UUID> hidden() {
        return hidden;
    }

    public String label() {
        return label;
    }

    public boolean isHidden(UUID id) {
        return id != null && hidden.contains(id);
    }

    /**
     * Position of {@code id} in the explicit order, or {@link Integer#MAX_VALUE}
     * when the user never ranked it. Precomputed at construction, so sorting a
     * catalog is O(n log n) rather than the O(n^2 log n) that repeated
     * {@code List.indexOf} produced in the render path.
     */
    public int rankOf(UUID id) {
        if (id == null) {
            return Integer.MAX_VALUE;
        }
        Integer r = rank.get(id);
        return r == null ? Integer.MAX_VALUE : r;
    }

    public boolean isRanked(UUID id) {
        return id != null && rank.containsKey(id);
    }

    /** True when this profile holds nothing worth persisting. */
    public boolean isEmpty() {
        return order.isEmpty() && hidden.isEmpty();
    }

    /** Every id this profile references, whether ordered, hidden or both. */
    public Set<UUID> referencedIds() {
        LinkedHashSet<UUID> all = new LinkedHashSet<>(order);
        all.addAll(hidden);
        return Collections.unmodifiableSet(all);
    }

    // ----- transforms ---------------------------------------------------------

    public PreferenceProfile withLabel(String newLabel) {
        if (Objects.equals(label, newLabel == null ? "" : newLabel)) {
            return this;
        }
        return new PreferenceProfile(order, hidden, newLabel);
    }

    public PreferenceProfile hide(UUID id) {
        if (id == null || hidden.contains(id)) {
            return this;
        }
        LinkedHashSet<UUID> next = new LinkedHashSet<>(hidden);
        next.add(id);
        return new PreferenceProfile(order, Collections.unmodifiableSet(next), label);
    }

    public PreferenceProfile unhide(UUID id) {
        if (id == null || !hidden.contains(id)) {
            return this;
        }
        LinkedHashSet<UUID> next = new LinkedHashSet<>(hidden);
        next.remove(id);
        return new PreferenceProfile(order, Collections.unmodifiableSet(next), label);
    }

    /**
     * Rewrites the explicit order so it matches {@code visibleOrder} exactly at
     * the front, with any previously-ranked ids that are not currently visible
     * appended in their old relative order.
     *
     * <p>Keeping the non-visible tail is what lets a backpack that is temporarily
     * in a chest come back to its old position instead of jumping to the end.
     */
    public PreferenceProfile withVisibleOrder(List<UUID> visibleOrder) {
        List<UUID> front = normalizeOrder(visibleOrder);
        List<UUID> merged = new ArrayList<>(front.size() + order.size());
        merged.addAll(front);
        for (UUID id : order) {
            if (!front.contains(id)) {
                merged.add(id);
            }
        }
        if (merged.equals(order)) {
            return this;
        }
        return new PreferenceProfile(List.copyOf(merged), hidden, label);
    }

    /**
     * Applies a drag-and-drop result.
     *
     * @param moving          the dragged backpack; must be non-null and present in {@code identifiedVisible}
     * @param boundary        drop boundary in {@code 0..identifiedVisible.size()}
     * @param identifiedVisible the visible order at press time, containing only
     *                          backpacks that actually have a UUID
     * @return the updated profile, or {@code this} when the drop changes nothing
     */
    public PreferenceProfile reorderVisible(UUID moving, int boundary, List<UUID> identifiedVisible) {
        if (moving == null || identifiedVisible == null || identifiedVisible.isEmpty()) {
            return this;
        }
        List<UUID> normalized = normalizeOrder(identifiedVisible);
        int sourceIndex = normalized.indexOf(moving);
        if (sourceIndex < 0) {
            return this;
        }
        List<UUID> moved = OrderMath.moveToBoundary(normalized, sourceIndex, boundary);
        if (moved.equals(normalized)) {
            return this;
        }
        return withVisibleOrder(moved);
    }

    /**
     * Moves {@code moving} one position left ({@code delta < 0}) or right
     * ({@code delta > 0}) <em>within the currently visible order</em>.
     *
     * <p>The pre-0.8 implementation shifted the id inside the persisted list
     * instead. For an unranked backpack that list did not even contain the id,
     * so the menu offered a move that could not happen; for a partially ranked
     * list the visual neighbour and the list neighbour were different backpacks
     * and the tab jumped somewhere the user did not point at.
     */
    public PreferenceProfile moveWithinVisible(UUID moving, int delta, List<UUID> identifiedVisible) {
        if (moving == null || delta == 0 || identifiedVisible == null) {
            return this;
        }
        List<UUID> normalized = normalizeOrder(identifiedVisible);
        int sourceIndex = normalized.indexOf(moving);
        if (sourceIndex < 0) {
            return this;
        }
        List<UUID> moved = OrderMath.shift(normalized, sourceIndex, delta);
        if (moved.equals(normalized)) {
            return this;
        }
        return withVisibleOrder(moved);
    }

    /** True when {@link #moveWithinVisible} with this delta would change anything. */
    public static boolean canMoveWithinVisible(UUID moving, int delta, List<UUID> identifiedVisible) {
        if (moving == null || delta == 0 || identifiedVisible == null) {
            return false;
        }
        int index = identifiedVisible.indexOf(moving);
        if (index < 0) {
            return false;
        }
        int target = index + delta;
        return target >= 0 && target < identifiedVisible.size();
    }

    public PreferenceProfile resetOrder() {
        return order.isEmpty() ? this : new PreferenceProfile(List.of(), hidden, label);
    }

    public PreferenceProfile resetHidden() {
        return hidden.isEmpty() ? this : new PreferenceProfile(order, Set.of(), label);
    }

    /** Drops every reference to {@code id}, from both the order and the hidden set. */
    public PreferenceProfile forget(UUID id) {
        if (id == null || (!rank.containsKey(id) && !hidden.contains(id))) {
            return this;
        }
        List<UUID> nextOrder = new ArrayList<>(order);
        nextOrder.remove(id);
        LinkedHashSet<UUID> nextHidden = new LinkedHashSet<>(hidden);
        nextHidden.remove(id);
        return new PreferenceProfile(List.copyOf(nextOrder), Collections.unmodifiableSet(nextHidden), label);
    }

    /** Drops every reference to a backpack the player is no longer carrying. */
    public PreferenceProfile retainOnly(Collection<UUID> carried) {
        if (carried == null) {
            return this;
        }
        Set<UUID> keep = Set.copyOf(normalizeHidden(carried));
        List<UUID> nextOrder = new ArrayList<>(order.size());
        for (UUID id : order) {
            if (keep.contains(id)) {
                nextOrder.add(id);
            }
        }
        LinkedHashSet<UUID> nextHidden = new LinkedHashSet<>(hidden.size());
        for (UUID id : hidden) {
            if (keep.contains(id)) {
                nextHidden.add(id);
            }
        }
        if (nextOrder.size() == order.size() && nextHidden.size() == hidden.size()) {
            return this;
        }
        return new PreferenceProfile(List.copyOf(nextOrder), Collections.unmodifiableSet(nextHidden), label);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof PreferenceProfile other
                && order.equals(other.order)
                && hidden.equals(other.hidden)
                && label.equals(other.label);
    }

    @Override
    public int hashCode() {
        return Objects.hash(order, hidden, label);
    }

    @Override
    public String toString() {
        return "PreferenceProfile[order=" + order.size() + ", hidden=" + hidden.size() + "]";
    }
}
