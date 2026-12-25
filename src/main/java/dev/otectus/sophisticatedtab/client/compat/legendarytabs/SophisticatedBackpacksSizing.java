package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.catalog.StorageLayout;
import dev.otectus.sophisticatedtab.client.catalog.StorageLayoutMath;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * Computes Legendary Tabs geometry for {@code BackpackScreen}, sizing from the
 * currently open backpack screen's wrapper when available before falling back
 * to the first visible carried backpack.
 */
public final class SophisticatedBackpacksSizing {

    private SophisticatedBackpacksSizing() {}

    public static int getWidth(Player player) {
        StorageLayout layout = resolveLayout(player);
        return StorageLayoutMath.width(layout, viewportHeight());
    }

    public static int getHeight(Player player) {
        StorageLayout layout = resolveLayout(player);
        return StorageLayoutMath.height(layout, viewportHeight());
    }

    private static StorageLayout resolveLayout(Player player) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            var openLayout = BackpackCatalogService.openBackpackLayout(mc.gui.screen(), player);
            if (openLayout.isPresent()) {
                return openLayout.get();
            }
        }
        return BackpackCatalogService.snapshot(player).primaryLayout();
    }

    private static int viewportHeight() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return StorageLayoutMath.VANILLA_INVENTORY_HEIGHT + 200;
        }
        return mc.getWindow().getGuiScaledHeight();
    }
}
