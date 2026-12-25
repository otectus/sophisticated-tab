package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import java.util.List;

import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sfiomn.legendarytabs.api.tabs_menu.DataDrivenTabBase;
import sfiomn.legendarytabs.api.tabs_menu.TabBase;
import sfiomn.legendarytabs.api.tabs_menu.TabsMenu;

// Drops the two LegendaryTabs tabs that this addon supersedes. The two have
// different scopes, because they are redundant for different reasons.
//
// 1. LegendaryTabs' Sophisticated Backpacks tab
//    (data/legendarytabs/tabs/sophisticated_backpacks.json) - a single button,
//    enabled whenever any sophisticatedbackpacks item is carried, that fires
//    the mod's "open backpack" keybind. Our per-backpack tabs supersede it, so
//    it is dropped from every screen they reach - determined by looking for
//    them rather than by naming screens, so it follows TabScreenAttacher onto
//    screens neither class can name at compile time. On a screen without our
//    tabs (were one to exist) LegendaryTabs' button is the only backpack access
//    there is, and removing it would take away function rather than duplicate.
//
//    Worth recording, because it looks like our bug: LegendaryTabs' condition
//    for this tab is item_in_inventory, whose implementation walks only
//    Player.getInventory().items. That excludes armor, offhand, the cursor, and
//    every Curios slot - so the tab lights up while a backpack sits in a normal
//    slot and goes dark the instant it is equipped to the Curios back slot.
//    LegendaryTabs implements ITEM_IN_CURIO and OR condition types, but the
//    shipped sophisticated_backpacks.json uses neither.
//
// 2. LegendaryTabs' built-in InventoryTab. 2.0 added
//    TabsMenu.fanOutInventoryTab(), which adds it to *every* registered screen
//    at priority 10 - including BackpackScreen, which LegendaryTabs itself
//    seeds from the JSON above. Our BackToInventoryTab is also priority 10 and
//    draws the same legendarytabs:textures/gui/inventory.png, so the two sat
//    side by side as indistinguishable buttons. We keep ours rather than defer
//    to LegendaryTabs' because InventoryTab.openTargetScreen is a bare
//    Minecraft.setScreen(new InventoryScreen(player)) with no container close -
//    exactly the server-side desync BackpackOpenCoordinator was written to
//    avoid in v0.6.0.
//
// Both removals have to happen client-side. LegendaryTabs loads the data-driven
// definitions through a server-side datapack listener and syncs the result to
// the client, while this mod is client-only (see mods.toml) - so shipping a
// datapack override with "enabled": false would silently stop working on a
// dedicated server, where our jar is absent.
public final class RedundantTabSuppressor {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab");

    // The "id" field of LegendaryTabs' bundled tab definition. Matched together
    // with the DataDrivenTabBase type below rather than on its own: the id is
    // unnamespaced, and removing every tab in the game that happens to call
    // itself "sophisticated_backpacks" is more than we mean to do.
    private static final String NATIVE_BACKPACK_TAB_ID = "sophisticated_backpacks";

    // InventoryTab lives in LegendaryTabs' client internals rather than its api
    // package, so it is matched by name instead of imported - an import would
    // make us fail to link against a future release that relocates it, for a
    // tab we only want to hide.
    private static final String INVENTORY_TAB_CLASS = "sfiomn.legendarytabs.client.tabs_menu.InventoryTab";

    // Reaching into another mod's registry is cosmetic here, so a failure is
    // logged and swallowed. Latched because this runs on every backpack screen
    // that opens and a broken LegendaryTabs would otherwise flood the log.
    private static boolean warned = false;

    private RedundantTabSuppressor() {}

    // HIGHEST so this runs before LegendaryTabs' own ScreenEvent.Init.Post
    // listener, which subscribes at default priority and builds the TabButton
    // widgets from these lists.
    //
    // Screen init is the right cadence rather than a one-shot at setup:
    // TabRegistry.reloadTabs() re-registers every data-driven tab and re-runs
    // fanOutInventoryTab() on world join and on /reload, so both entries come
    // back and have to be dropped again.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        try {
            // resolveScreenIdentity is LegendaryTabs' own lookup - it unwraps
            // FTB-style wrapper screens before falling back to getClass(), so
            // this matches the key LegendaryTabs filed the screen under.
            Class<?> screenClass = TabsMenu.resolveScreenIdentity(event.getScreen());
            TabsMenu.ScreenInfo info = TabsMenu.getScreenInfo(screenClass);
            if (info == null || info.tabs == null) {
                return;
            }

            // LegendaryTabs' generic backpack button is only redundant where our
            // per-backpack tabs actually are. Deciding that by looking for them
            // rather than by naming screens means this follows TabScreenAttacher
            // automatically - including onto screens neither class can name.
            boolean supersededHere = hostsOurBackpackTabs(info);

            // Its inventory tab, by contrast, is only redundant on the backpack
            // screen, which is the one place BackToInventoryTab duplicates it.
            // Everywhere else it is the legitimate way back to the inventory and
            // we leave it alone.
            boolean dropInventoryTab = screenClass == BackpackScreen.class;

            if (!supersededHere && !dropInventoryTab) {
                return;
            }
            for (List<TabBase> tabs : info.tabs.values()) {
                tabs.removeIf(tab -> isRedundant(tab, supersededHere, dropInventoryTab));
            }
        } catch (RuntimeException | LinkageError e) {
            warnOnce(e);
        }
    }

    private static boolean hostsOurBackpackTabs(TabsMenu.ScreenInfo info) {
        for (List<TabBase> bucket : info.tabs.values()) {
            for (TabBase tab : bucket) {
                if (tab instanceof BackpackTab) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isRedundant(TabBase tab, boolean supersededHere, boolean dropInventoryTab) {
        if (supersededHere
                && tab instanceof DataDrivenTabBase
                && NATIVE_BACKPACK_TAB_ID.equals(tab.getId())) {
            return true;
        }
        return dropInventoryTab && INVENTORY_TAB_CLASS.equals(tab.getClass().getName());
    }

    private static void warnOnce(Throwable e) {
        if (warned) {
            return;
        }
        warned = true;
        LOG.warn(
                "Could not curate the LegendaryTabs row on the backpack screen (internals changed?) - {}: {}",
                e.getClass().getSimpleName(),
                e.getMessage());
    }
}
