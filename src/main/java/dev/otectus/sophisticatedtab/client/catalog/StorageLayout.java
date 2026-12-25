package dev.otectus.sophisticatedtab.client.catalog;

/**
 * The three numbers that decide how wide and tall Sophisticated Backpacks draws
 * a storage screen, captured once at discovery time.
 *
 * <p>Capturing them, instead of holding on to the {@code IBackpackWrapper} and
 * asking it again every frame, matters for two reasons: a capability handle can
 * be invalidated while we still hold it (the stack is moved, merged or consumed),
 * and reading through it in the render path meant the sizing suppliers Legendary
 * Tabs calls per frame walked the whole inventory again.
 *
 * @param totalRows    the wrapper's slot rows
 * @param totalSlots   the wrapper's total inventory slots
 * @param columnsTaken columns consumed by upgrades
 */
public record StorageLayout(int totalRows, int totalSlots, int columnsTaken) {

    /** Layout of a plain vanilla inventory, used when no backpack is available. */
    public static final StorageLayout NONE = new StorageLayout(0, 0, 0);

    public StorageLayout {
        totalRows = Math.max(totalRows, 0);
        totalSlots = Math.max(totalSlots, 0);
        columnsTaken = Math.max(columnsTaken, 0);
    }
}
