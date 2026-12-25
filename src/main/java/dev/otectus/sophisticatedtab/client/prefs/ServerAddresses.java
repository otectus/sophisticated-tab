package dev.otectus.sophisticatedtab.client.prefs;

import java.util.Locale;

/**
 * Canonicalises the connection address vanilla reports in {@code ServerData.ip}
 * so that one server is one preference profile.
 *
 * <p>Vanilla stores whatever the user typed into the multiplayer screen, so the
 * same server can arrive as {@code Example.COM}, {@code example.com:25565} or
 * {@code example.com}. Those are the same endpoint and must not produce three
 * profiles. Normalisation lowercases the host (host names and IPv6 hex digits
 * are both case-insensitive), drops the default port, and always brackets IPv6
 * literals so {@code ::1} and {@code [::1]:25566} can never be confused with
 * each other or parsed as a host/port split at the wrong colon.
 *
 * <p>Deliberate non-goal: DNS aliases are <em>not</em> unified. {@code play.example.com}
 * and {@code 203.0.113.7} stay separate profiles even when they resolve to one
 * machine, because resolving them would mean a blocking DNS lookup on the client
 * thread and would silently merge profiles when a shared host's DNS changes.
 */
public final class ServerAddresses {

    /** Vanilla's default Minecraft port; omitted from the canonical form. */
    public static final int DEFAULT_PORT = 25565;

    private ServerAddresses() {}

    /**
     * @param raw the address as vanilla recorded it, possibly null/blank
     * @return a canonical {@code host} or {@code host:port} form; {@code ""} when
     *         the input carries no usable host
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return "";
        }

        String host;
        String portPart = null;

        if (trimmed.charAt(0) == '[') {
            // Bracketed IPv6, optionally followed by :port.
            int close = trimmed.indexOf(']');
            if (close < 0) {
                // Malformed; treat the whole thing as an opaque host so we still
                // scope deterministically instead of throwing on a user string.
                return trimmed.toLowerCase(Locale.ROOT);
            }
            host = trimmed.substring(1, close);
            String rest = trimmed.substring(close + 1);
            if (rest.startsWith(":")) {
                portPart = rest.substring(1);
            } else if (!rest.isEmpty()) {
                return trimmed.toLowerCase(Locale.ROOT);
            }
            return format(host, portPart, true);
        }

        int firstColon = trimmed.indexOf(':');
        int lastColon = trimmed.lastIndexOf(':');
        if (firstColon < 0) {
            return format(trimmed, null, false);
        }
        if (firstColon != lastColon) {
            // More than one colon and no brackets: a bare IPv6 literal. There is
            // no port to split off — a port would have required brackets.
            return format(trimmed, null, true);
        }
        host = trimmed.substring(0, lastColon);
        portPart = trimmed.substring(lastColon + 1);
        return format(host, portPart, false);
    }

    private static String format(String host, String portPart, boolean ipv6) {
        String canonicalHost = host.trim().toLowerCase(Locale.ROOT);
        if (canonicalHost.isEmpty()) {
            return "";
        }
        if (ipv6) {
            canonicalHost = "[" + canonicalHost + "]";
        }
        Integer port = parsePort(portPart);
        if (port == null || port == DEFAULT_PORT) {
            return canonicalHost;
        }
        return canonicalHost + ":" + port;
    }

    private static Integer parsePort(String portPart) {
        if (portPart == null || portPart.isEmpty()) {
            return null;
        }
        try {
            int port = Integer.parseInt(portPart.trim());
            return (port > 0 && port <= 65535) ? port : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
