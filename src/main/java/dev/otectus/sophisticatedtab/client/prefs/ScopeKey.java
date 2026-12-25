package dev.otectus.sophisticatedtab.client.prefs;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Identifies which preference profile belongs to the current play context.
 *
 * <p>Single-player scopes by save-<em>folder</em> name (stable across renames and
 * distinct across recreate-with-the-same-display-name). Multiplayer scopes by the
 * normalised connection address. The player UUID is always part of the scope so a
 * second account on one machine does not inherit the first account's layout.
 * {@link Kind#UNKNOWN} is a sentinel used before a world is loaded; it is never
 * persisted.
 *
 * <h2>Storage key format</h2>
 *
 * <pre>
 *   v3:sp:&lt;base64url(folder)&gt;:&lt;player-uuid&gt;
 *   v3:mp:&lt;base64url(normalized-address)&gt;:&lt;player-uuid&gt;
 * </pre>
 *
 * <p>The v2 format sanitised the identity by replacing every character of
 * {@code /\:*?"<>|} with {@code _}. That is lossy and therefore collision-prone:
 * a server reachable at {@code host:25565} and a (differently configured) entry
 * literally named {@code host_25565} both encoded to {@code host_25565}, so two
 * distinct identities silently shared one profile and overwrote each other's tab
 * order. Base64url of the UTF-8 bytes is injective, so distinct identities always
 * produce distinct keys.
 *
 * <p>Base64 costs human readability, so every persisted profile also carries a
 * non-authoritative {@code label} for people reading the JSON. The label is never
 * used to look anything up.
 */
public record ScopeKey(Kind kind, String identity, UUID playerUuid) {

    public enum Kind { SINGLEPLAYER, MULTIPLAYER, UNKNOWN }

    public static final ScopeKey UNKNOWN = new ScopeKey(Kind.UNKNOWN, "", null);

    /** Prefix of every key this build writes. */
    public static final String V3_PREFIX = "v3:";
    /** Prefix of keys written by the 0.6.x/0.7.x schema. */
    public static final String V2_PREFIX = "v2:";
    /** Prefix under which v1 (display-name keyed) profiles were parked. */
    public static final String V1_LEGACY_PREFIX = "legacy/";

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();

    public ScopeKey {
        Objects.requireNonNull(kind, "kind");
        identity = identity == null ? "" : identity;
    }

    public static ScopeKey singleplayer(String levelFolder, UUID playerUuid) {
        return new ScopeKey(Kind.SINGLEPLAYER, levelFolder, playerUuid);
    }

    /** Normalises the address before it becomes part of the identity. */
    public static ScopeKey multiplayer(String rawAddress, UUID playerUuid) {
        String normalized = ServerAddresses.normalize(rawAddress);
        if (normalized.isEmpty()) {
            return UNKNOWN;
        }
        return new ScopeKey(Kind.MULTIPLAYER, normalized, playerUuid);
    }

    public boolean isPersistent() {
        return kind != Kind.UNKNOWN && playerUuid != null && !identity.isEmpty();
    }

    /** The JSON key this scope is stored under in schema v3. */
    public String toStorageKey() {
        if (!isPersistent()) {
            return V3_PREFIX + "unknown";
        }
        return V3_PREFIX + kindTag() + ":" + encode(identity) + ":" + playerUuid;
    }

    /**
     * The JSON key this same scope would have had under schema v2. Used only to
     * find a pre-existing profile during lazy migration; never written.
     */
    public String toLegacyV2StorageKey() {
        if (!isPersistent()) {
            return V2_PREFIX + "unknown";
        }
        return V2_PREFIX + kindTag() + "/" + sanitizeV2(identity) + "/" + playerUuid;
    }

    /**
     * Human-readable hint written alongside the profile. Not parsed back, so it
     * may be lossy; it exists purely so someone opening the JSON can tell which
     * world or server a profile belongs to.
     */
    public String label() {
        if (!isPersistent()) {
            return "unknown";
        }
        return kindTag() + "/" + identity;
    }

    private String kindTag() {
        return switch (kind) {
            case SINGLEPLAYER -> "sp";
            case MULTIPLAYER -> "mp";
            case UNKNOWN -> "unknown";
        };
    }

    private static String encode(String raw) {
        return ENCODER.encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    /** Inverse of {@link #encode}; used by tests and by diagnostics tooling. */
    public static Optional<String> decodeIdentity(String storageKey) {
        if (storageKey == null || !storageKey.startsWith(V3_PREFIX)) {
            return Optional.empty();
        }
        String[] parts = storageKey.split(":", 4);
        if (parts.length != 4) {
            return Optional.empty();
        }
        try {
            return Optional.of(new String(Base64.getUrlDecoder().decode(parts[2]), StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Reproduces the exact v2 sanitiser so migration can locate an existing
     * profile. Intentionally frozen: changing it would orphan real user data.
     */
    static String sanitizeV2(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "_";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c < 0x20 || "/\\:*?\"<>|".indexOf(c) >= 0) {
                sb.append('_');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
