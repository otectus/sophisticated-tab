package dev.otectus.sophisticatedtab.client.prefs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

/**
 * Total, side-effect-free translation between {@code tab_preferences.json} text
 * and {@link PreferenceState}.
 *
 * <p>"Total" is the point: {@link #parse(String)} never throws for any input,
 * including a truncated file, a JSON array at the root, a {@code version} that
 * is a string or a fraction, a profile whose value is a number, a UUID that is
 * not a UUID, or an array with a million entries. Every rejection is reported as
 * a diagnostic instead. The previous implementation caught three exception types
 * and let {@code NumberFormatException} from {@code getAsInt()} escape into
 * client startup.
 *
 * <h2>Why the schema version does not drive key interpretation</h2>
 *
 * Profiles are classified by key prefix, not by the declared version. A file
 * whose {@code version} was hand-edited to nonsense still loads its {@code v3:}
 * profiles correctly, and a {@code v2:} key is still recognised as migratable
 * data rather than being reinterpreted as a current-schema key. The version
 * field is only consulted to detect a file written by a <em>newer</em> build.
 */
public final class PreferencesCodec {

    /** Defensive cap on per-profile array length; a longer array is truncated. */
    static final int MAX_IDS_PER_ARRAY = 4096;
    /** Defensive cap on profile count; extra profiles are dropped. */
    static final int MAX_PROFILES = 4096;

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .serializeNulls()
            .create();

    private PreferencesCodec() {}

    public enum Status {
        /** Parsed cleanly, nothing to report. */
        OK,
        /** Parsed, but invalid or duplicate data was dropped; a rewrite is warranted. */
        NORMALIZED,
        /** Contains profiles from an older schema that can still be migrated. */
        MIGRATABLE,
        /** Written by a newer build: load read-only and never overwrite. */
        FUTURE_SCHEMA,
        /** Not usable as preferences at all; the caller should quarantine the file. */
        CORRUPT
    }

    /**
     * @param state       always non-null; {@link PreferenceState#EMPTY} on corruption
     * @param status      how the caller should treat the file
     * @param diagnostics human-readable, deliberately free of UUIDs and server
     *                    addresses so they are safe to log and to paste into a
     *                    bug report
     */
    public record ParseOutcome(PreferenceState state, Status status, List<String> diagnostics) {
        public boolean isCorrupt() {
            return status == Status.CORRUPT;
        }
    }

    // ----- parsing ------------------------------------------------------------

    public static ParseOutcome parse(String json) {
        List<String> diagnostics = new ArrayList<>();
        JsonElement root;
        try {
            root = JsonParser.parseString(json == null ? "" : json);
        } catch (RuntimeException e) {
            diagnostics.add("File is not valid JSON: " + e.getClass().getSimpleName());
            return new ParseOutcome(PreferenceState.EMPTY, Status.CORRUPT, List.copyOf(diagnostics));
        }
        if (root == null || !root.isJsonObject()) {
            diagnostics.add("Root element is not a JSON object.");
            return new ParseOutcome(PreferenceState.EMPTY, Status.CORRUPT, List.copyOf(diagnostics));
        }

        JsonObject obj = root.getAsJsonObject();
        Integer declaredVersion = readVersion(obj, diagnostics);
        boolean futureSchema = declaredVersion != null && declaredVersion > PreferenceState.SCHEMA_VERSION;
        if (futureSchema) {
            diagnostics.add("File declares schema v" + declaredVersion + ", newer than this build's v"
                    + PreferenceState.SCHEMA_VERSION + "; loading read-only so it is not downgraded.");
        }

        boolean settingsTabHidden = readBoolean(obj, "settingsTabHidden", false);
        TabLayoutMode layoutMode = TabLayoutMode.parse(readString(obj, "layoutMode"), TabLayoutMode.ADAPTIVE);
        int maxBackpackTabs = readInt(obj, "maxBackpackTabs", 0, diagnostics);

        Map<String, PreferenceProfile> active = new LinkedHashMap<>();
        Map<String, PreferenceProfile> legacy = new LinkedHashMap<>();
        boolean normalized = readProfiles(obj, "profiles", active, legacy, diagnostics);
        // A v3 file keeps its preserved older-schema data in its own object.
        normalized |= readProfiles(obj, "legacyProfiles", legacy, legacy, diagnostics);

        int loadedVersion = declaredVersion == null ? PreferenceState.SCHEMA_VERSION : declaredVersion;
        PreferenceState state = new PreferenceState(
                futureSchema ? loadedVersion : PreferenceState.SCHEMA_VERSION,
                futureSchema,
                settingsTabHidden,
                layoutMode,
                maxBackpackTabs,
                active,
                legacy);

        Status status;
        if (futureSchema) {
            status = Status.FUTURE_SCHEMA;
        } else if (!legacy.isEmpty()) {
            status = Status.MIGRATABLE;
        } else if (normalized || !diagnostics.isEmpty()) {
            status = Status.NORMALIZED;
        } else {
            status = Status.OK;
        }
        return new ParseOutcome(state, status, List.copyOf(diagnostics));
    }

    /**
     * Reads {@code version} without ever throwing. Accepts an integral number;
     * reports and ignores anything else.
     */
    private static Integer readVersion(JsonObject obj, List<String> diagnostics) {
        JsonElement e = obj.get("version");
        if (e == null || e.isJsonNull()) {
            return null;
        }
        if (!e.isJsonPrimitive()) {
            diagnostics.add("'version' is not a primitive; ignoring it.");
            return null;
        }
        JsonPrimitive p = e.getAsJsonPrimitive();
        if (!p.isNumber()) {
            diagnostics.add("'version' is not a number; ignoring it.");
            return null;
        }
        try {
            double d = p.getAsDouble();
            if (d != Math.rint(d) || Double.isNaN(d) || Double.isInfinite(d)) {
                diagnostics.add("'version' is not an integer; ignoring it.");
                return null;
            }
            if (d > Integer.MAX_VALUE || d < Integer.MIN_VALUE) {
                diagnostics.add("'version' is out of range; ignoring it.");
                return null;
            }
            return (int) d;
        } catch (RuntimeException ex) {
            diagnostics.add("'version' could not be read as a number; ignoring it.");
            return null;
        }
    }

    private static boolean readBoolean(JsonObject obj, String key, boolean fallback) {
        JsonElement e = obj.get(key);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) {
            return fallback;
        }
        return e.getAsBoolean();
    }

    private static String readString(JsonObject obj, String key) {
        JsonElement e = obj.get(key);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) {
            return null;
        }
        return e.getAsString();
    }

    private static int readInt(JsonObject obj, String key, int fallback, List<String> diagnostics) {
        JsonElement e = obj.get(key);
        if (e == null || e.isJsonNull()) {
            return fallback;
        }
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) {
            diagnostics.add("'" + key + "' is not a number; using the default.");
            return fallback;
        }
        try {
            double d = e.getAsDouble();
            if (Double.isNaN(d) || Double.isInfinite(d) || d > Integer.MAX_VALUE || d < Integer.MIN_VALUE) {
                diagnostics.add("'" + key + "' is out of range; using the default.");
                return fallback;
            }
            return (int) d;
        } catch (RuntimeException ex) {
            diagnostics.add("'" + key + "' could not be read; using the default.");
            return fallback;
        }
    }

    /**
     * Reads a profiles object, routing each entry into {@code active} or
     * {@code legacy} by key prefix.
     *
     * @return true when anything had to be dropped or de-duplicated
     */
    private static boolean readProfiles(JsonObject root, String memberName,
                                        Map<String, PreferenceProfile> active,
                                        Map<String, PreferenceProfile> legacy,
                                        List<String> diagnostics) {
        JsonElement member = root.get(memberName);
        if (member == null || member.isJsonNull()) {
            return false;
        }
        if (!member.isJsonObject()) {
            diagnostics.add("'" + memberName + "' is not an object; ignoring it.");
            return true;
        }

        boolean normalized = false;
        int accepted = 0;
        int skippedUnknownScope = 0;
        int skippedMalformed = 0;

        for (Map.Entry<String, JsonElement> entry : member.getAsJsonObject().entrySet()) {
            if (accepted >= MAX_PROFILES) {
                diagnostics.add("More than " + MAX_PROFILES + " profiles in '" + memberName + "'; the rest were dropped.");
                normalized = true;
                break;
            }
            String key = entry.getKey();
            if (key == null || key.isEmpty()) {
                skippedMalformed++;
                continue;
            }
            // An ephemeral scope must never have been written; if a malformed
            // write or a manual edit produced one, drop it so it cannot spread.
            if (key.equals(ScopeKey.V3_PREFIX + "unknown") || key.equals(ScopeKey.V2_PREFIX + "unknown")
                    || key.equals("unknown")) {
                skippedUnknownScope++;
                continue;
            }
            if (!entry.getValue().isJsonObject()) {
                skippedMalformed++;
                continue;
            }
            JsonObject p = entry.getValue().getAsJsonObject();
            IdReadResult order = readUuids(p, "orderedBackpacks");
            IdReadResult hidden = readUuids(p, "hiddenBackpacks");
            normalized |= order.dropped() > 0 || hidden.dropped() > 0;

            String label = readString(p, "label");
            PreferenceProfile profile = PreferenceProfile.of(order.ids(), hidden.ids(), label);

            // An empty profile carries no information; keeping it would make the
            // file grow one entry per world ever visited.
            if (profile.isEmpty()) {
                continue;
            }
            if (key.startsWith(ScopeKey.V3_PREFIX)) {
                active.put(key, profile);
            } else {
                legacy.put(key, profile);
            }
            accepted++;
        }

        if (skippedUnknownScope > 0) {
            diagnostics.add("Dropped " + skippedUnknownScope + " ephemeral-scope profile(s) from '" + memberName + "'.");
            normalized = true;
        }
        if (skippedMalformed > 0) {
            diagnostics.add("Dropped " + skippedMalformed + " malformed profile entr(ies) from '" + memberName + "'.");
            normalized = true;
        }
        return normalized;
    }

    private record IdReadResult(List<UUID> ids, int dropped) {}

    private static IdReadResult readUuids(JsonObject parent, String key) {
        JsonElement e = parent.get(key);
        if (e == null || !e.isJsonArray()) {
            return new IdReadResult(List.of(), e == null || e.isJsonNull() ? 0 : 1);
        }
        JsonArray arr = e.getAsJsonArray();
        List<UUID> out = new ArrayList<>(Math.min(arr.size(), MAX_IDS_PER_ARRAY));
        int dropped = 0;
        for (JsonElement element : arr) {
            if (out.size() >= MAX_IDS_PER_ARRAY) {
                dropped += arr.size() - out.size();
                break;
            }
            if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                dropped++;
                continue;
            }
            try {
                out.add(UUID.fromString(element.getAsString()));
            } catch (IllegalArgumentException ex) {
                dropped++;
            }
        }
        return new IdReadResult(out, dropped);
    }

    // ----- serialising --------------------------------------------------------

    /**
     * Renders {@code state} as deterministic pretty JSON. Called on the client
     * thread from an immutable snapshot, so the resulting string can safely be
     * handed to a background writer.
     */
    public static String serialize(PreferenceState state) {
        JsonObject root = new JsonObject();
        root.addProperty("version", PreferenceState.SCHEMA_VERSION);
        root.addProperty("settingsTabHidden", state.settingsTabHidden());
        root.addProperty("layoutMode", state.layoutMode().name());
        root.addProperty("maxBackpackTabs", state.maxBackpackTabs());
        root.add("profiles", profilesToJson(state.profiles()));
        if (!state.legacyProfiles().isEmpty()) {
            root.add("legacyProfiles", profilesToJson(state.legacyProfiles()));
        }
        return GSON.toJson(root);
    }

    private static JsonObject profilesToJson(Map<String, PreferenceProfile> profiles) {
        JsonObject out = new JsonObject();
        // PreferenceState already stores profiles in sorted order.
        for (Map.Entry<String, PreferenceProfile> e : profiles.entrySet()) {
            PreferenceProfile profile = e.getValue();
            JsonObject p = new JsonObject();
            if (!profile.label().isEmpty()) {
                p.addProperty("label", profile.label());
            }
            JsonArray order = new JsonArray();
            for (UUID id : profile.order()) {
                order.add(id.toString());
            }
            p.add("orderedBackpacks", order);
            JsonArray hidden = new JsonArray();
            for (UUID id : profile.hidden()) {
                hidden.add(id.toString());
            }
            p.add("hiddenBackpacks", hidden);
            out.add(e.getKey(), p);
        }
        return out;
    }
}
