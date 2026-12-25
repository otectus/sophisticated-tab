package dev.otectus.sophisticatedtab.client.backpack;

import java.util.Optional;

import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.catalog.BackpackDiscovery;
import dev.otectus.sophisticatedtab.client.catalog.BackpackEntry;
import dev.otectus.sophisticatedtab.client.catalog.BackpackTarget;
import dev.otectus.sophisticatedtab.client.host.HostManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.network.PacketDistributor;
import net.p3pp3rf1y.sophisticatedbackpacks.network.BackpackOpenPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Revalidates targets and coordinates server-authoritative container close/open
 * transitions without recentering the mouse cursor.
 */
public final class BackpackOpenCoordinator {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/open");
    private static volatile BackpackTarget lastOpenedTarget;

    private BackpackOpenCoordinator() {}

    public static Optional<BackpackTarget> lastOpenedTarget() {
        return Optional.ofNullable(lastOpenedTarget);
    }

    public static boolean openBackpack(BackpackEntry requested) {
        if (requested == null) {
            return false;
        }
        LocalPlayer lp = Minecraft.getInstance().player;
        if (lp == null || lp.connection == null) {
            return false;
        }

        BackpackDiscovery.Result fresh = BackpackDiscovery.scan(lp);
        Optional<BackpackEntry> resolved = BackpackTargetResolver.resolveForOpen(requested, fresh.entries());
        if (resolved.isEmpty()) {
            LOG.debug("Cancelled stale backpack open for {}", requested.target());
            BackpackCatalogService.invalidate();
            HostManager.requestRefresh();
            return false;
        }

        BackpackTarget target = resolved.get().target();
        lastOpenedTarget = target;
        closeQuietly(lp);
        sendOpen(target.slot(), target.identifier(), target.handlerName());
        return true;
    }

    public static void openInventoryFromBackpack(Player player) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer lp = mc.player;
        if (lp == null || lp.connection == null) {
            return;
        }
        lastOpenedTarget = null;
        HostManager.onReturnToInventory();
        closeQuietly(lp);
        mc.setScreen(new InventoryScreen(player));
    }

    /**
     * Detaches any open server container menu (such as a backpack GUI) before opening a
     * standalone client screen (e.g. {@code BackpackSettingsScreen}) that may navigate to other
     * container screens via top tabs.
     */
    public static void prepareForStandaloneScreen() {
        lastOpenedTarget = null;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer lp = mc.player;
        if (lp == null || lp.connection == null) {
            return;
        }
        closeQuietly(lp);
    }

    /**
     * Reconciles client {@code containerMenu} after a third-party tab (such as Mod Tabs'
     * {@code InventoryTab}) opens {@link InventoryScreen} without resetting
     * {@code lp.containerMenu} back to {@code lp.inventoryMenu}.
     */
    public static void normalizeInventoryMenuIfStale() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer lp = mc.player;
        if (lp != null && mc.screen instanceof InventoryScreen && lp.containerMenu != lp.inventoryMenu) {
            lp.containerMenu.removed(lp);
            lp.containerMenu = lp.inventoryMenu;
        }
    }

    private static void closeQuietly(LocalPlayer lp) {
        normalizeInventoryMenuIfStale();
        AbstractContainerMenu current = lp.containerMenu;
        boolean nothingToClean =
                current == lp.inventoryMenu
                        && current.getCarried().isEmpty()
                        && !(current instanceof InventoryMenu inv && hasNonEmptyCraftingState(inv));
        if (nothingToClean) {
            return;
        }
        lp.connection.send(new ServerboundContainerClosePacket(current.containerId));
        current.removed(lp);
        lp.containerMenu = lp.inventoryMenu;
    }

    private static void sendOpen(int slot, String identifier, String handlerName) {
        PacketDistributor.sendToServer(new BackpackOpenPayload(slot, identifier, handlerName));
    }

    private static boolean hasNonEmptyCraftingState(InventoryMenu inv) {
        for (int i = InventoryMenu.RESULT_SLOT; i < InventoryMenu.CRAFT_SLOT_END; i++) {
            if (!inv.getSlot(i).getItem().isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
