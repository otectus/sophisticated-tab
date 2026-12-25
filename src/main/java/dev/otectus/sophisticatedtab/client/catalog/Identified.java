package dev.otectus.sophisticatedtab.client.catalog;

import java.util.Optional;
import java.util.UUID;

/**
 * The minimum a catalogue element must expose for ordering: an optional stable
 * identity and the position discovery found it at.
 *
 * <p>Existing as an interface is what keeps {@link CatalogOrdering} free of any
 * Minecraft type, so the ordering rules can be tested exhaustively against plain
 * records rather than against live {@code ItemStack}s.
 */
public interface Identified {

    /**
     * The backpack's contents UUID. Empty for a freshly crafted backpack that has
     * not been opened yet, and treated as empty for a backpack whose UUID is
     * shared with another carried stack — in both cases there is nothing stable
     * to persist a preference against.
     */
    Optional<UUID> uuid();

    /** Position in Sophisticated Backpacks' provider walk; stable between scans. */
    int discoveryIndex();
}
