package dev.otectus.sophisticatedtab.client.prefs;

import java.io.IOException;
import java.util.Optional;

/**
 * The filesystem seam.
 *
 * <p>Everything above this interface is pure logic that can be unit-tested; a
 * fake implementation lets the tests exercise permission-denied, disk-full,
 * atomic-move-unsupported and repeated-failure paths that are otherwise
 * impossible to reach without deliberately breaking a real config directory.
 */
public interface PreferenceStore {

    /**
     * @return the stored document, or empty when nothing has been written yet
     * @throws IOException if the document exists but cannot be read
     */
    Optional<String> read() throws IOException;

    /**
     * Replaces the stored document as atomically as the platform allows.
     *
     * @throws IOException if the replacement did not happen; the caller must
     *                     retain its pending state and retry
     */
    void write(String content) throws IOException;

    /**
     * Moves an unusable document aside so it is preserved for inspection but no
     * longer read on the next launch.
     *
     * @return a description of where it went, for logging
     */
    Optional<String> quarantine() throws IOException;

    /**
     * Takes a one-time safety copy before the first write of a migrated or
     * newer-schema document. Must not fail the caller if a copy already exists.
     */
    void backup(String tag) throws IOException;

    /** Short human-readable identification of the backing location, for logs. */
    String describe();
}
