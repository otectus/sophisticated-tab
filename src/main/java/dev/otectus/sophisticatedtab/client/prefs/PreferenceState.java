package dev.otectus.sophisticatedtab.client.prefs;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * The complete, immutable preference model: everything that round-trips through
 * {@code tab_preferences.json}.
 *
 * <p>Storage always serialises an instance of this class rather than the live
 * model, so a write can never observe a half-applied mutation and a background
 * writer never races the client thread over a mutable map.
 *
 * @param schemaVersion      the schema version this state was loaded from (or the
 *                           current one for a fresh state)
 * @param readOnly           true when the file on disk was written by a newer
 *                           build; the repository refuses to mutate or overwrite
 *                           so a downgrade cannot destroy a forward-compatible file
 * @param settingsTabHidden  global chrome flag, not per world
 * @param layoutMode         how aggressively to claim strip slots
 * @param maxBackpackTabs    user-imposed cap on individual backpack tabs;
 *                           {@code 0} means "use the measured budget"
 * @param profiles           active profiles keyed by {@link ScopeKey#toStorageKey()}
 * @param legacyProfiles     profiles from older schemas, preserved verbatim and
 *                           never read by the running game
 */
public record PreferenceState(
        int schemaVersion,
        boolean readOnly,
        boolean settingsTabHidden,
        TabLayoutMode layoutMode,
        int maxBackpackTabs,
        Map<String, PreferenceProfile> profiles,
        Map<String, PreferenceProfile> legacyProfiles) {

    /** Schema this build writes. */
    public static final int SCHEMA_VERSION = 3;

    /** Hard ceiling on individually registered backpack tabs (matches host tab pool). */
    public static final int MAX_BACKPACK_TAB_POOL = 36;

    public static final PreferenceState EMPTY = new PreferenceState(
            SCHEMA_VERSION, false, false, TabLayoutMode.ADAPTIVE, 0, Map.of(), Map.of());

    public PreferenceState {
        layoutMode = layoutMode == null ? TabLayoutMode.ADAPTIVE : layoutMode;
        maxBackpackTabs = clampMaxTabs(maxBackpackTabs);
        profiles = immutableSorted(profiles);
        legacyProfiles = immutableSorted(legacyProfiles);
    }

    private static int clampMaxTabs(int raw) {
        if (raw <= 0) {
            return 0;
        }
        return Math.min(raw, MAX_BACKPACK_TAB_POOL);
    }

    /**
     * Sorted so the serialised file has a stable key order. Without this a save
     * triggered by an unrelated change produces a shuffled diff and looks like
     * data loss to anyone inspecting or version-controlling their config.
     */
    private static Map<String, PreferenceProfile> immutableSorted(Map<String, PreferenceProfile> raw) {
        if (raw == null || raw.isEmpty()) {
            return Map.of();
        }
        TreeMap<String, PreferenceProfile> sorted = new TreeMap<>();
        for (Map.Entry<String, PreferenceProfile> e : raw.entrySet()) {
            if (e.getKey() != null && e.getValue() != null) {
                sorted.put(e.getKey(), e.getValue());
            }
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(sorted));
    }

    /**
     * Profile for {@code key}, or {@link PreferenceProfile#EMPTY}.
     *
     * <p>Crucially this does <em>not</em> create and register an entry. The old
     * {@code computeIfAbsent} accessor meant that merely rendering a tab in a
     * world the user had never customised produced an empty profile that was
     * then serialised, so the file grew a permanent record of every world ever
     * visited.
     */
    public PreferenceProfile profile(String key) {
        if (key == null) {
            return PreferenceProfile.EMPTY;
        }
        return profiles.getOrDefault(key, PreferenceProfile.EMPTY);
    }

    public boolean hasProfile(String key) {
        return key != null && profiles.containsKey(key);
    }

    /**
     * Returns a state with {@code key} bound to {@code profile}, or {@code this}
     * when nothing changes. An empty profile is removed rather than stored, which
     * keeps "reset everything" from leaving a permanent husk in the file.
     */
    public PreferenceState withProfile(String key, PreferenceProfile profile) {
        if (key == null || profile == null) {
            return this;
        }
        PreferenceProfile existing = profiles.get(key);
        boolean removing = profile.isEmpty();
        if (removing && existing == null) {
            return this;
        }
        if (!removing && profile.equals(existing)) {
            return this;
        }
        LinkedHashMap<String, PreferenceProfile> next = new LinkedHashMap<>(profiles);
        if (removing) {
            next.remove(key);
        } else {
            next.put(key, profile);
        }
        return new PreferenceState(schemaVersion, readOnly, settingsTabHidden, layoutMode,
                maxBackpackTabs, next, legacyProfiles);
    }

    public PreferenceState withSettingsTabHidden(boolean hidden) {
        if (hidden == settingsTabHidden) {
            return this;
        }
        return new PreferenceState(schemaVersion, readOnly, hidden, layoutMode,
                maxBackpackTabs, profiles, legacyProfiles);
    }

    public PreferenceState withLayoutMode(TabLayoutMode mode) {
        if (mode == null || mode == layoutMode) {
            return this;
        }
        return new PreferenceState(schemaVersion, readOnly, settingsTabHidden, mode,
                maxBackpackTabs, profiles, legacyProfiles);
    }

    public PreferenceState withMaxBackpackTabs(int max) {
        int clamped = clampMaxTabs(max);
        if (clamped == maxBackpackTabs) {
            return this;
        }
        return new PreferenceState(schemaVersion, readOnly, settingsTabHidden, layoutMode,
                clamped, profiles, legacyProfiles);
    }

    public PreferenceState withLegacyProfiles(Map<String, PreferenceProfile> legacy) {
        return new PreferenceState(schemaVersion, readOnly, settingsTabHidden, layoutMode,
                maxBackpackTabs, profiles, legacy);
    }

    public PreferenceState asReadOnly(int loadedVersion) {
        return new PreferenceState(loadedVersion, true, settingsTabHidden, layoutMode,
                maxBackpackTabs, profiles, legacyProfiles);
    }

    /** Legacy profile under {@code key}, if one was preserved from an older schema. */
    public PreferenceProfile legacyProfile(String key) {
        if (key == null) {
            return PreferenceProfile.EMPTY;
        }
        return legacyProfiles.getOrDefault(key, PreferenceProfile.EMPTY);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PreferenceState other
                && schemaVersion == other.schemaVersion
                && readOnly == other.readOnly
                && settingsTabHidden == other.settingsTabHidden
                && layoutMode == other.layoutMode
                && maxBackpackTabs == other.maxBackpackTabs
                && profiles.equals(other.profiles)
                && legacyProfiles.equals(other.legacyProfiles);
    }

    @Override
    public int hashCode() {
        return Objects.hash(schemaVersion, readOnly, settingsTabHidden, layoutMode,
                maxBackpackTabs, profiles, legacyProfiles);
    }
}
