package dev.otectus.sophisticatedtab.client.host;

import net.minecraft.client.gui.screens.Screen;

/** Host-specific callback registered by the active tab host adapter. */
@FunctionalInterface
public interface TabHostBridge {
    void requestRefresh();

    default boolean isEditing(Screen screen) {
        return false;
    }

    default void onReturnToInventory() {}
}
