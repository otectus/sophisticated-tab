package dev.otectus.sophisticatedtab.client.catalog;

import java.util.Objects;

/**
 * The triple Sophisticated Backpacks' server handler needs in order to open one
 * specific backpack: which inventory handler holds it, which sub-inventory
 * inside that handler, and which slot.
 *
 * <p>Kept separate from the rest of the entry because it is the only part that
 * has to survive an inventory rearrangement check: a slot index is <em>not</em>
 * a stable identity, so before a target is sent it is revalidated against the
 * stack that currently occupies it.
 */
public record BackpackTarget(String handlerName, String identifier, int slot) {

    public BackpackTarget {
        handlerName = handlerName == null ? "" : handlerName;
        identifier = identifier == null ? "" : identifier;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof BackpackTarget other
                && slot == other.slot
                && handlerName.equals(other.handlerName)
                && identifier.equals(other.identifier);
    }

    @Override
    public int hashCode() {
        return Objects.hash(handlerName, identifier, slot);
    }
}
