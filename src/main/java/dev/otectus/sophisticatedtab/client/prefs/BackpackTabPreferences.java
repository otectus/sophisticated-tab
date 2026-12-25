package dev.otectus.sophisticatedtab.client.prefs;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Client-facing facade over the preference layer.
 *
 * <p>Everything the UI needs is a scope-free call; the facade resolves the active
 * {@link ScopeKey} and delegates to the {@link PreferenceRepository}. Reads return
 * immutable data, and mutators report whether they changed anything so callers can
 * skip a redundant catalogue rebuild.
 *
 * <p>All access is from the client thread.
 */
public final class BackpackTabPreferences {

    private static final PreferenceRepository REPOSITORY = new PreferenceRepository();

    private BackpackTabPreferences() {}

    public static PreferenceRepository repository() {
        return REPOSITORY;
    }

    public static ScopeKey scope() {
        return ProfileResolver.activeScope();
    }

    /**
     * The profile for the world or server the player is currently in.
     *
     * <p>Returns {@link PreferenceProfile#EMPTY} before a world is loaded. Unlike
     * the pre-0.8 accessor this never creates a profile as a side effect of being
     * read, so merely visiting a world does not add a permanent entry to the file.
     */
    public static PreferenceProfile current() {
        return REPOSITORY.profileFor(scope());
    }

    /** Monotonic counter; changes only when a mutation actually changed state. */
    public static long revision() {
        return REPOSITORY.revision();
    }

    public static boolean isReadOnly() {
        return REPOSITORY.isReadOnly();
    }

    // ----- per-scope mutations ------------------------------------------------

    public static boolean hide(UUID id) {
        return REPOSITORY.hide(scope(), id);
    }

    public static boolean unhide(UUID id) {
        return REPOSITORY.unhide(scope(), id);
    }

    public static boolean setHidden(UUID id, boolean hidden) {
        return REPOSITORY.setHidden(scope(), id, hidden);
    }

    public static boolean reorderVisible(UUID moving, int boundary, List<UUID> identifiedVisible) {
        return REPOSITORY.reorderVisible(scope(), moving, boundary, identifiedVisible);
    }

    public static boolean moveWithinVisible(UUID moving, int delta, List<UUID> identifiedVisible) {
        return REPOSITORY.moveWithinVisible(scope(), moving, delta, identifiedVisible);
    }

    public static boolean resetOrder() {
        return REPOSITORY.resetOrder(scope());
    }

    public static boolean resetHidden() {
        return REPOSITORY.resetHidden(scope());
    }

    public static boolean forget(UUID id) {
        return REPOSITORY.forget(scope(), id);
    }

    public static boolean cleanUnused(Collection<UUID> carried) {
        return REPOSITORY.cleanUnused(scope(), carried);
    }

    // ----- global chrome preferences -----------------------------------------

    public static boolean isSettingsTabHidden() {
        return REPOSITORY.isSettingsTabHidden();
    }

    public static boolean setSettingsTabHidden(boolean hidden) {
        return REPOSITORY.setSettingsTabHidden(hidden);
    }

    public static TabLayoutMode layoutMode() {
        return REPOSITORY.layoutMode();
    }

    public static boolean setLayoutMode(TabLayoutMode mode) {
        return REPOSITORY.setLayoutMode(mode);
    }

    /** {@code 0} means "use the measured strip budget". */
    public static int maxBackpackTabs() {
        return REPOSITORY.maxBackpackTabs();
    }

    public static boolean setMaxBackpackTabs(int max) {
        return REPOSITORY.setMaxBackpackTabs(max);
    }
}
