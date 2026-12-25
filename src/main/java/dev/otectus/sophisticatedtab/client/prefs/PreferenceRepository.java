package dev.otectus.sophisticatedtab.client.prefs;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * The single owner of mutable preference state.
 *
 * <p>Callers no longer receive live collections; every read returns an immutable
 * {@link PreferenceProfile} or {@link PreferenceState}. Every mutation is
 * validated, reports whether it actually changed anything, and — only when it
 * did — bumps {@link #revision()}.
 *
 * <h2>Why a revision instead of a dirty flag</h2>
 *
 * The previous model had a boolean that the save path <em>consumed</em> before
 * it checked its failure cap. Once the cap was hit, later mutations set the flag,
 * the save path cleared it without writing, and those changes were lost with no
 * indication. A monotonic revision cannot be consumed: the writer records the
 * revision it successfully persisted, and anything newer is still pending no
 * matter how many attempts failed in between.
 *
 * <h2>Read-only mode</h2>
 *
 * When the file on disk was written by a newer build, the repository refuses all
 * mutations. Silently accepting them would mean the next save rewrote a
 * forward-compatible file at this build's older schema and destroyed fields this
 * version does not understand.
 */
public final class PreferenceRepository {

    private volatile PreferenceState state = PreferenceState.EMPTY;
    private volatile long revision = 1L;
    /** Revision at which the current state was loaded; nothing before it needs saving. */
    private volatile long loadedRevision = 1L;
    private volatile boolean migrationBackupPending;
    private boolean readOnlyReported;

    /** Scopes whose v2 profile has already been looked up, so we try exactly once. */
    private final Set<String> migrationChecked = new HashSet<>();

    // ----- lifecycle ----------------------------------------------------------

    /**
     * Installs freshly loaded state.
     *
     * @param loaded          the parsed state
     * @param needsRewrite    true when the file should be rewritten even though the
     *                        user changed nothing (normalisation dropped invalid
     *                        data, or a legacy schema was read)
     */
    public synchronized void load(PreferenceState loaded, boolean needsRewrite) {
        this.state = loaded == null ? PreferenceState.EMPTY : loaded;
        this.migrationChecked.clear();
        this.readOnlyReported = false;
        this.migrationBackupPending = !this.state.legacyProfiles().isEmpty();
        this.revision++;
        this.loadedRevision = needsRewrite && !this.state.readOnly() ? this.revision - 1 : this.revision;
    }

    public PreferenceState snapshot() {
        return state;
    }

    public long revision() {
        return revision;
    }

    /** Revision the persistence layer should consider already durable at load time. */
    public long loadedRevision() {
        return loadedRevision;
    }

    public boolean isReadOnly() {
        return state.readOnly();
    }

    /**
     * True exactly once after a legacy profile was carried forward, so the caller
     * can take a one-time safety copy of the old file before overwriting it.
     */
    public synchronized boolean consumeMigrationBackupRequest() {
        if (!migrationBackupPending) {
            return false;
        }
        migrationBackupPending = false;
        return true;
    }

    // ----- global settings ----------------------------------------------------

    public boolean isSettingsTabHidden() {
        return state.settingsTabHidden();
    }

    public boolean setSettingsTabHidden(boolean hidden) {
        return apply(s -> s.withSettingsTabHidden(hidden));
    }

    public TabLayoutMode layoutMode() {
        return state.layoutMode();
    }

    public boolean setLayoutMode(TabLayoutMode mode) {
        return apply(s -> s.withLayoutMode(mode));
    }

    /** {@code 0} means "use whatever the strip measurement allows". */
    public int maxBackpackTabs() {
        return state.maxBackpackTabs();
    }

    public boolean setMaxBackpackTabs(int max) {
        return apply(s -> s.withMaxBackpackTabs(max));
    }

    // ----- profiles -----------------------------------------------------------

    /**
     * The profile for {@code scope}, migrating a matching schema-v2 profile on
     * first use.
     *
     * <p>Migration is lazy and per-scope on purpose. Eagerly rewriting every v2
     * key would have to guess which world each one belonged to, and a v2 key that
     * was already the product of the lossy sanitiser cannot be disambiguated at
     * all — two different servers may share one. Doing it only for the scope the
     * player is actually in means the runtime identity supplies the missing
     * information, and the original entries stay on disk untouched.
     */
    public synchronized PreferenceProfile profileFor(ScopeKey scope) {
        if (scope == null || !scope.isPersistent()) {
            return PreferenceProfile.EMPTY;
        }
        String key = scope.toStorageKey();
        if (state.hasProfile(key)) {
            return state.profile(key);
        }
        if (!state.readOnly() && migrationChecked.add(key)) {
            PreferenceProfile legacy = state.legacyProfile(scope.toLegacyV2StorageKey());
            if (!legacy.isEmpty()) {
                PreferenceProfile carried = legacy.withLabel(scope.label());
                state = state.withProfile(key, carried);
                revision++;
                migrationBackupPending = true;
                return carried;
            }
        }
        return PreferenceProfile.EMPTY;
    }

    public boolean hide(ScopeKey scope, UUID id) {
        return mutateProfile(scope, p -> p.hide(id));
    }

    public boolean unhide(ScopeKey scope, UUID id) {
        return mutateProfile(scope, p -> p.unhide(id));
    }

    public boolean setHidden(ScopeKey scope, UUID id, boolean hidden) {
        return hidden ? hide(scope, id) : unhide(scope, id);
    }

    /**
     * Commits a drag. {@code identifiedVisible} must contain only backpacks that
     * actually have a UUID — a UUID-less tab has no stable identity to persist,
     * and letting a {@code null} through here is what used to write a {@code null}
     * into the order list and then throw inside the serializer on a later tick.
     */
    public boolean reorderVisible(ScopeKey scope, UUID moving, int boundary, List<UUID> identifiedVisible) {
        return mutateProfile(scope, p -> p.reorderVisible(moving, boundary, identifiedVisible));
    }

    public boolean moveWithinVisible(ScopeKey scope, UUID moving, int delta, List<UUID> identifiedVisible) {
        return mutateProfile(scope, p -> p.moveWithinVisible(moving, delta, identifiedVisible));
    }

    public boolean resetOrder(ScopeKey scope) {
        return mutateProfile(scope, PreferenceProfile::resetOrder);
    }

    public boolean resetHidden(ScopeKey scope) {
        return mutateProfile(scope, PreferenceProfile::resetHidden);
    }

    public boolean forget(ScopeKey scope, UUID id) {
        return mutateProfile(scope, p -> p.forget(id));
    }

    public boolean cleanUnused(ScopeKey scope, Collection<UUID> carried) {
        return mutateProfile(scope, p -> p.retainOnly(carried));
    }

    // ----- internals ----------------------------------------------------------

    private synchronized boolean mutateProfile(ScopeKey scope, UnaryOperator<PreferenceProfile> transform) {
        if (scope == null || !scope.isPersistent() || refuseIfReadOnly()) {
            return false;
        }
        String key = scope.toStorageKey();
        PreferenceProfile before = profileFor(scope);
        PreferenceProfile after = transform.apply(before);
        if (after == before || after.equals(before)) {
            return false;
        }
        PreferenceState next = state.withProfile(key, after.withLabel(scope.label()));
        if (next == state) {
            return false;
        }
        state = next;
        revision++;
        return true;
    }

    private synchronized boolean apply(UnaryOperator<PreferenceState> transform) {
        if (refuseIfReadOnly()) {
            return false;
        }
        PreferenceState next = transform.apply(state);
        if (next == state) {
            return false;
        }
        state = next;
        revision++;
        return true;
    }

    /** @return true when the mutation must be refused */
    private boolean refuseIfReadOnly() {
        if (!state.readOnly()) {
            return false;
        }
        if (!readOnlyReported) {
            readOnlyReported = true;
            ReadOnlyNotice.report();
        }
        return true;
    }

    /**
     * Indirection so the pure repository does not depend on a logging framework
     * in unit tests; the client bootstrap installs a real reporter.
     */
    public static final class ReadOnlyNotice {
        private static volatile Runnable reporter = () -> {};

        private ReadOnlyNotice() {}

        public static void setReporter(Runnable r) {
            reporter = r == null ? () -> {} : r;
        }

        static void report() {
            reporter.run();
        }
    }
}
