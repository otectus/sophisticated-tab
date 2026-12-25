package dev.otectus.sophisticatedtab.client.prefs;

/**
 * Logging seam for the preference layer.
 *
 * <p>Keeping the storage classes free of a concrete logger lets the failure and
 * backoff paths be unit-tested by asserting on recorded messages, and keeps the
 * pure model compilable without any Minecraft or Forge type on the classpath.
 *
 * <p>Implementations must never include a full player UUID, a server address or
 * the whole preference document in a message logged above debug level.
 */
public interface PreferenceDiagnostics {

    PreferenceDiagnostics NOOP = new PreferenceDiagnostics() {
        @Override public void info(String message) {}
        @Override public void warn(String message, Throwable cause) {}
        @Override public void error(String message, Throwable cause) {}
    };

    void info(String message);

    void warn(String message, Throwable cause);

    void error(String message, Throwable cause);
}
