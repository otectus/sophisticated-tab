package dev.otectus.sophisticatedtab.client.catalog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.backpack.BackpackContextAccess;
import dev.otectus.sophisticatedtab.client.prefs.BackpackTabPreferences;
import dev.otectus.sophisticatedtab.client.prefs.PreferenceProfile;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.IBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;

/**
 * Host-agnostic memoised snapshot service for carried backpacks, shared across
 * tab rendering, sizing, row refresh, context menus, and the settings screen.
 */
public final class BackpackCatalogService {

    private static long epoch;
    private static long generation;

    private static long cachedEpoch = -1L;
    private static long cachedRevision = -1L;
    private static UUID cachedPlayer;
    private static BackpackCatalogSnapshot cachedSnapshot = BackpackCatalogSnapshot.EMPTY;

    private BackpackCatalogService() {}

    public static void nextEpoch() {
        epoch++;
    }

    public static void invalidate() {
        cachedEpoch = -1L;
        cachedRevision = -1L;
        cachedPlayer = null;
        cachedSnapshot = BackpackCatalogSnapshot.EMPTY;
    }

    public static BackpackCatalogSnapshot snapshot(Player player) {
        if (player == null) {
            return BackpackCatalogSnapshot.EMPTY;
        }
        UUID playerId = player.getUUID();
        long revision = BackpackTabPreferences.revision();
        if (epoch == cachedEpoch && revision == cachedRevision && playerId.equals(cachedPlayer)) {
            return cachedSnapshot;
        }

        BackpackDiscovery.Result scan = BackpackDiscovery.scan(player);
        PreferenceProfile prefs = BackpackTabPreferences.current();
        List<BackpackEntry> orderedVisible = CatalogOrdering.project(scan.entries(), prefs);
        List<BackpackEntry> visible = CatalogOrdering.applyTabCap(
                orderedVisible, BackpackTabPreferences.maxBackpackTabs());
        List<BackpackEntry> hidden = CatalogOrdering.hiddenOf(scan.entries(), prefs);

        cachedSnapshot = new BackpackCatalogSnapshot(
                ++generation,
                revision,
                scan.entries(),
                orderedVisible,
                visible,
                hidden,
                BackpackCatalogSnapshot.indexBy(scan.entries()),
                scan.duplicateUuids());
        cachedEpoch = epoch;
        cachedRevision = revision;
        cachedPlayer = playerId;
        return cachedSnapshot;
    }

    public static List<BackpackEntry> visible(Player player) {
        return snapshot(player).visible();
    }

    public static List<BackpackEntry> orderedVisible(Player player) {
        return snapshot(player).orderedVisible();
    }

    public static List<BackpackEntry> allCarried(Player player) {
        return snapshot(player).discovered();
    }

    public static List<UUID> identifiedVisible(Player player) {
        return snapshot(player).identifiedVisibleIds();
    }

    public static List<UUID> identifiedOrderedVisible(Player player) {
        return snapshot(player).identifiedOrderedVisibleIds();
    }

    /**
     * Cheap per-tick fingerprint covering tab count, identities, physical slot
     * routes, visual appearance (dye/rename), tab cap, and global Settings tab visibility.
     */
    public static int stripSignature(Player player) {
        List<BackpackEntry> visible = visible(player);
        int hash = visible.size();
        for (BackpackEntry e : visible) {
            hash = hash * 31 + e.uuid().map(UUID::hashCode).orElse(0);
            hash = hash * 31 + e.target().hashCode();
            hash = hash * 31 + e.visualHash();
        }
        hash = hash * 31 + BackpackTabPreferences.maxBackpackTabs();
        hash = hash * 31 + (BackpackTabPreferences.isSettingsTabHidden() ? 1 : 0);
        return hash;
    }

    /**
     * Determines whether {@code entry} corresponds to the currently open
     * {@link BackpackScreen}, matching the physical slot route so two linked
     * endpoints never highlight simultaneously and placed/nested bags do not
     * light up a carried tab.
     */
    public static boolean isEntryActive(BackpackEntry entry, Screen currentScreen, Player player) {
        if (entry == null || player == null || !(currentScreen instanceof BackpackScreen backpackScreen)) {
            return false;
        }
        AbstractContainerMenu menu = backpackScreen.getMenu();
        if (!(menu instanceof BackpackContainer container)) {
            return false;
        }
        BackpackContext context = container.getBackpackContext();
        if (!BackpackContextAccess.isTopLevelCarriedItemContext(context)) {
            return false;
        }

        Optional<BackpackTarget> openTarget = BackpackContextAccess.itemTarget(context);
        if (openTarget.isPresent()) {
            return entry.matchesTarget(openTarget.get());
        }

        // Reflective fallback only when BackpackContext.Item fields could not be read.
        if (entry.isLinkedEndpoint()) {
            return dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator.lastOpenedTarget()
                    .map(entry::matchesTarget)
                    .orElse(false);
        }
        IBackpackWrapper openWrapper = context.getBackpackWrapper(player);
        if (openWrapper == null) {
            return false;
        }
        Optional<UUID> openUuid = openWrapper.getContentsUuid();
        if (openUuid.isEmpty()) {
            return dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator.lastOpenedTarget()
                    .map(entry::matchesTarget)
                    .orElse(false);
        }
        return entry.uuid().map(id -> id.equals(openUuid.get())).orElse(false);
    }

    public static Optional<StorageLayout> openBackpackLayout(Screen currentScreen, Player player) {
        if (player == null || !(currentScreen instanceof BackpackScreen backpackScreen)) {
            return Optional.empty();
        }
        AbstractContainerMenu menu = backpackScreen.getMenu();
        if (!(menu instanceof BackpackContainer container)) {
            return Optional.empty();
        }
        BackpackContext context = container.getBackpackContext();
        if (context == null) {
            return Optional.empty();
        }
        try {
            IBackpackWrapper wrapper = context.getBackpackWrapper(player);
            if (wrapper == null) {
                return Optional.empty();
            }
            return Optional.of(new StorageLayout(
                    wrapper.getNumberOfSlotRows(),
                    wrapper.getInventoryHandler().getSlots(),
                    wrapper.getColumnsTaken()));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
