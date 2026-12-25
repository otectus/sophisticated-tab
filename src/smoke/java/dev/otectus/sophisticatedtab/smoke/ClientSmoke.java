package dev.otectus.sophisticatedtab.smoke;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mojang.blaze3d.platform.InputConstants;
import dev.otectus.sophisticatedtab.client.backpack.BackpackInventoryAccess;
import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.backpack.LinkedStorageAccess;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.catalog.BackpackDiscovery;
import dev.otectus.sophisticatedtab.client.catalog.BackpackEntry;
import dev.otectus.sophisticatedtab.client.catalog.BackpackTarget;
import dev.otectus.sophisticatedtab.client.catalog.StorageLayout;
import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import dev.otectus.sophisticatedtab.client.gui.BackpackTabContextMenu;
import dev.otectus.sophisticatedtab.client.host.HostKind;
import dev.otectus.sophisticatedtab.client.host.HostManager;
import dev.otectus.sophisticatedtab.client.input.KeyBindings;
import dev.otectus.sophisticatedtab.client.prefs.BackpackTabPreferences;
import dev.otectus.sophisticatedtab.client.prefs.PreferenceState;
import dev.otectus.sophisticatedtab.client.prefs.PreferencesCodec;
import dev.otectus.sophisticatedtab.client.prefs.PreferencesStorage;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Host-agnostic, isolated real client/server integration suite for Forge 1.20.1. Never ships in the addon jar. */
public final class ClientSmoke {
    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/smoke");

    private static int phase;
    private static int cooldown;
    private static int ticks;
    private static String waitingScreen;
    private static Screen parent;
    private static List<BackpackEntry> carried;
    private static int openMenu;
    private static boolean accessoryModLoaded;
    private static boolean linkedStorageSupported;
    private static int curiosWaitRetries;

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(ClientSmoke::tick);
    }

    private static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (phase == -1) return;
        try {
            if (++ticks > 6000) throw new AssertionError("Smoke timed out in phase " + phase);
            if (phase == 0 && mc.screen != null && !mc.screen.getClass().getName().equals(waitingScreen)) {
                waitingScreen = mc.screen.getClass().getName();
                LOG.info("Waiting for initial screen: {}", waitingScreen);
                if (waitingScreen.equals("net.minecraftforge.client.gui.LoadingErrorScreen")) {
                    net.minecraftforge.fml.ModLoader.get().getWarnings().forEach(w -> LOG.error("Load warning: {}", w.formatToString()));
                    throw new AssertionError("Forge reported a loading error or warning");
                }
            }
            if (cooldown-- > 0 || mc.getOverlay() != null) return;
            if (phase == 0) {
                if (mc.screen == null) return;
                if (!(mc.screen instanceof TitleScreen)
                        && !mc.screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen")) return;
                mc.options.pauseOnLostFocus = false;
                if (!Boolean.getBoolean("sophisticatedtab.keepExistingPrefs")) {
                    BackpackTabPreferences.repository().load(PreferenceState.EMPTY, false);
                }
                mc.options.guiScale().set(mc.getWindow().getHeight() < 580 ? 1 : 2);
                mc.resizeDisplay();
                accessoryModLoaded = ModList.get().isLoaded("accessories") || ModList.get().isLoaded("curios");
                linkedStorageSupported = hasLinkedStorageClasses();
                curiosWaitRetries = 0;
                phase++;
                mc.createWorldOpenFlows().createFreshLevel("parity-" + System.currentTimeMillis(),
                        new LevelSettings("Parity test", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                                true, new GameRules(), WorldDataConfiguration.DEFAULT),
                        new WorldOptions(42, false, false),
                        registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                                .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
                return;
            }
            if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;

            if (HostManager.activeHost() == HostKind.NONE) {
                runMissingHostPhases(mc);
                return;
            }

            if (phase >= 1 && phase < 31 && mc.getWindow().getHeight() < 580 && mc.options.guiScale().get() != 1) {
                mc.options.guiScale().set(1);
                mc.resizeDisplay();
            }

            switch (phase) {
                case 1 -> {
                    // 0 bags baseline
                    onServer(() -> clearAllBags(serverPlayer()));
                    mc.setScreen(new InventoryScreen(mc.player));
                    next(15);
                }
                case 2 -> {
                    BackpackCatalogService.invalidate();
                    require(BackpackDiscovery.scan(mc.player).entries().isEmpty(), "0 bags discovered");
                    assertRow(0);
                    // 1 bag in back slot (if Curios/Accessories loaded) else slot 5
                    onServer(() -> {
                        ServerPlayer p = serverPlayer();
                        ItemStack twin1 = backpack("backpack", 99, "Twin Pack");
                        if (accessoryModLoaded) {
                            equipBackSlot(p, twin1);
                        } else {
                            p.getInventory().setItem(5, twin1);
                        }
                        p.inventoryMenu.broadcastChanges();
                    });
                    next(20);
                }
                case 3 -> {
                    BackpackCatalogService.invalidate();
                    var one = BackpackDiscovery.scan(mc.player).entries();
                    if ((one.size() != 1 || countBackpackButtons(mc.screen) != 1)
                            && accessoryModLoaded && curiosWaitRetries < 15) {
                        curiosWaitRetries++;
                        LOG.info("Waiting for accessory sync/tag-cache refresh (attempt={}, gameTime={}, entries={}, buttons={})",
                                curiosWaitRetries, mc.level.getGameTime(), one.size(), countBackpackButtons(mc.screen));
                        cooldown = 15;
                        return;
                    }
                    require(one.size() == 1,
                            "single carried/equipped bag discovered as 1 entry (count=" + one.size() + ", gameTime=" + mc.level.getGameTime() + ")");
                    assertRow(1);
                    if (accessoryModLoaded) {
                        var rawTuples = new java.util.ArrayList<String>();
                        BackpackInventoryAccess.runOnBackpacks(mc.player, (stack, handler, identifier, slot) -> {
                            rawTuples.add(handler + "/" + identifier + "/" + slot + "@idHash=" + System.identityHashCode(stack));
                            return false;
                        });
                        var entry0 = one.get(0);
                        LOG.info("ACCESSORY_ENUMERATION_EVIDENCE rawTuples={} deduplicatedTarget={} aliasedTargets={} uuid={}",
                                rawTuples, entry0.target(), entry0.aliasedTargets(), entry0.uuid());
                        capture("01-accessory-single");
                    }
                    // Add visually identical separate bag (#98) in main slot 0
                    onServer(() -> {
                        ServerPlayer p = serverPlayer();
                        p.getInventory().setItem(0, backpack("backpack", 98, "Twin Pack"));
                        p.inventoryMenu.broadcastChanges();
                    });
                    next(15);
                }
                case 4 -> {
                    BackpackCatalogService.invalidate();
                    var two = BackpackDiscovery.scan(mc.player).entries();
                    require(two.size() == 2, "two visually identical separate bags produce 2 distinct tabs");
                    assertRow(2);
                    // Open tab 0 of identical pair
                    openTab(mc.player, 0);
                    next(15);
                }
                case 5 -> {
                    require(mc.screen instanceof BackpackScreen, "first of two identical bags opens");
                    openMenu = mc.player.containerMenu.containerId;
                    openTab(mc.player, 1);
                    next(15);
                }
                case 6 -> {
                    require(mc.screen instanceof BackpackScreen && mc.player.containerMenu.containerId != openMenu,
                            "second identical bag opens its own distinct container");
                    BackpackOpenCoordinator.openInventoryFromBackpack(mc.player);
                    next(15);
                }
                case 7 -> {
                    require(mc.screen instanceof InventoryScreen, "returned before UUID-less check");
                    onServer(() -> {
                        ServerPlayer p = serverPlayer();
                        require(p.containerMenu == p.inventoryMenu, "server returned to inventoryMenu");
                        clearAllBags(p);
                        ItemStack uninit = uninitializedBackpack("backpack");
                        if (accessoryModLoaded) {
                            equipBackSlot(p, uninit);
                        } else {
                            p.getInventory().setItem(2, uninit);
                        }
                        p.inventoryMenu.broadcastChanges();
                    });
                    next(15);
                }
                case 8 -> {
                    BackpackCatalogService.invalidate();
                    var firstScan = BackpackDiscovery.scan(mc.player).entries();
                    var secondScan = BackpackDiscovery.scan(mc.player).entries();
                    require(firstScan.size() == 1 && secondScan.size() == 1
                                    && firstScan.get(0).uuid().isEmpty() && secondScan.get(0).uuid().isEmpty(),
                            "single uninitialized back/slot bag produces 1 UUID-less tab without NBT mutation");
                    assertRow(1);
                    onServer(() -> {
                        ServerPlayer p = serverPlayer();
                        p.getInventory().setItem(0, uninitializedBackpack("backpack"));
                        p.inventoryMenu.broadcastChanges();
                    });
                    next(15);
                }
                case 9 -> {
                    BackpackCatalogService.invalidate();
                    var uuidLess = BackpackDiscovery.scan(mc.player).entries();
                    require(uuidLess.size() == 2, "two uninitialized UUID-less bags stay distinct");
                    require(uuidLess.get(0).uuid().isEmpty() && uuidLess.get(1).uuid().isEmpty(),
                            "UUID-less bags retain empty identity without NBT mutation");
                    assertRow(2);
                    if (linkedStorageSupported) {
                        onServer(() -> {
                            ServerPlayer p = serverPlayer();
                            clearAllBags(p);
                            ItemStack bagA = backpack("backpack", 77, "Linked Leather Primary", Items.REDSTONE);
                            ItemStack bagB = linkExistingSecondary(p, bagA, uninitializedBackpack("diamond_backpack"));
                            bagB.setHoverName(Component.literal("Linked Diamond Secondary"));
                            ItemStack bagC = uninitializedBackpack("diamond_backpack");
                            bagC.setHoverName(Component.literal("Unopened Diamond Primary"));
                            ItemStack bagD = linkExistingSecondary(p, bagC, uninitializedBackpack("backpack"));
                            bagD.setHoverName(Component.literal("Linked Leather Secondary"));
                            p.getInventory().setItem(0, bagA);
                            p.getInventory().setItem(1, bagB);
                            p.getInventory().setItem(2, bagC);
                            p.getInventory().setItem(3, bagD);
                            p.inventoryMenu.broadcastChanges();
                        });
                    }
                    next(20);
                }
                case 10 -> {
                    java.util.List<String> regressionFailures = new java.util.ArrayList<>();
                    if (linkedStorageSupported) {
                        BackpackCatalogService.invalidate();
                        var linked = BackpackDiscovery.scan(mc.player).entries();
                        require(linked.size() == 4, "two distinct linked pairs (4 carriers) produce 4 physical tabs");
                        for (BackpackEntry entry : linked) {
                            require(entry.isLinkedEndpoint(), "linked endpoint detected for " + entry.displayName().getString());
                        }
                        require(!linked.get(0).uuid().orElseThrow().equals(linked.get(1).uuid().orElseThrow()),
                                "linked group 1 endpoints use distinct physical endpoint UUIDs");
                        require(!linked.get(2).uuid().orElseThrow().equals(linked.get(3).uuid().orElseThrow()),
                                "linked group 2 endpoints use distinct physical endpoint UUIDs");
                        if (linked.get(1).layout().totalRows() != 3 || linked.get(1).layout().totalSlots() != 27) {
                            regressionFailures.add("linked Diamond secondary on 27-slot Leather group reported layout="
                                    + linked.get(1).layout() + " (expected 3 rows / 27 slots)");
                        } else {
                            LOG.info("PASS: linked Diamond secondary matches 27-slot Leather group capacity");
                        }
                        if (linked.get(3).layout().totalRows() != 9 || linked.get(3).layout().totalSlots() != 108) {
                            regressionFailures.add("linked Leather secondary on unopened 108-slot Diamond group reported layout="
                                    + linked.get(3).layout() + " (expected 9 rows / 108 slots)");
                        } else {
                            LOG.info("PASS: linked Leather secondary matches 108-slot Diamond group capacity");
                        }
                        BackpackTabPreferences.setHidden(linked.get(0).uuid().orElseThrow(), true);
                        BackpackCatalogService.invalidate();
                        require(BackpackCatalogService.visible(mc.player).size() == 3,
                                "hiding one linked endpoint keeps sibling and second group visible");
                        BackpackTabPreferences.setHidden(linked.get(0).uuid().orElseThrow(), false);
                        assertRow(4);
                    } else {
                        LOG.info("PASS: skipped linked endpoint check (legacy Core without LinkedStorageStackData)");
                    }

                    // Regression 2: Open Tab Settings keybind while InventoryScreen is open (even with gear hidden)
                    var openKeyProbe = InputConstants.Type.KEYSYM.getOrCreate(80);
                    KeyBindings.OPEN_SETTINGS.setKey(openKeyProbe);
                    KeyMapping.resetMapping();
                    BackpackTabPreferences.setSettingsTabHidden(true);
                    mc.setScreen(new InventoryScreen(mc.player));
                    var openInMenuEvt = new ScreenEvent.KeyPressed.Pre(mc.screen, openKeyProbe.getValue(), 0, 0);
                    MinecraftForge.EVENT_BUS.post(openInMenuEvt);
                    if (!(mc.screen instanceof BackpackSettingsScreen)) {
                        regressionFailures.add("OPEN_SETTINGS keybind did not open BackpackSettingsScreen while InventoryScreen was open (actual="
                                + (mc.screen == null ? "null" : mc.screen.getClass().getSimpleName()) + ")");
                    } else {
                        LOG.info("PASS: OPEN_SETTINGS keybind opens BackpackSettingsScreen live from InventoryScreen");
                        mc.screen.onClose();
                    }
                    BackpackTabPreferences.setSettingsTabHidden(false);
                    KeyBindings.OPEN_SETTINGS.setKey(InputConstants.UNKNOWN);
                    KeyMapping.resetMapping();

                    // Regression 3: Mods-list Config screen factory recovery when gear hidden & both keybinds unbound
                    var modContainer = ModList.get().getModContainerById("sophisticatedtab").orElseThrow();
                    var screenFactory = net.minecraftforge.client.ConfigScreenHandler.getScreenFactoryFor(modContainer.getModInfo());
                    if (screenFactory.isEmpty()) {
                        regressionFailures.add("ConfigScreenHandler factory missing for sophisticatedtab (unbound missing-gear recovery unavailable)");
                    } else {
                        Screen parentInv = new InventoryScreen(mc.player);
                        Screen cfgScreen = screenFactory.get().apply(mc, parentInv);
                        require(cfgScreen instanceof BackpackSettingsScreen, "Mods Config factory creates BackpackSettingsScreen");
                    }

                    if (!regressionFailures.isEmpty()) {
                        throw new AssertionError("0.8.5 behavioral regressions failed:\n - " + String.join("\n - ", regressionFailures));
                    }

                    // Verify unlink transition on bagB (slot 1) preserves distinct unlinked bag without ghost tabs
                    if (linkedStorageSupported) {
                        onServer(() -> {
                            ServerPlayer p = serverPlayer();
                            ItemStack bagB = p.getInventory().getItem(1);
                            unlinkStack(bagB);
                            p.inventoryMenu.broadcastChanges();
                        });
                        BackpackCatalogService.invalidate();
                    }

                    // Verify 37+ carried backpacks (>36 pool cap): orderedVisible retains all 37 for Settings
                    onServer(() -> {
                        ServerPlayer p = serverPlayer();
                        clearAllBags(p);
                        for (int i = 0; i < 36; i++) {
                            p.getInventory().setItem(i, backpack("backpack", 500 + i, "Bulk Pack " + i));
                        }
                        p.getInventory().setItem(40, backpack("gold_backpack", 599, "Bulk Offhand 37"));
                        p.inventoryMenu.broadcastChanges();
                    });
                    BackpackCatalogService.invalidate();
                    // Wait on client sync happens before phase 11 overwrites canonical 4 bags; verify server-side scan directly on serverPlayer too
                    onServer(() -> {
                        var serverEntries = BackpackDiscovery.scan(serverPlayer()).entries();
                        require(serverEntries.size() == 37, "37 distinct bags (36 main + offhand) all discovered without loss");
                    });
                    // Setup canonical 4 bags with marker items inside bags 0 & 1
                    onServer(() -> {
                        ServerPlayer p = serverPlayer();
                        clearAllBags(p);
                        p.getInventory().setItem(0, backpack("backpack", 1, "Parity Backpack 1", Items.EMERALD));
                        p.getInventory().setItem(1, backpack("diamond_backpack", 2, "Parity Backpack 2", Items.AMETHYST_SHARD));
                        p.getInventory().setItem(38, backpack("iron_backpack", 3, "Parity Backpack 3", Items.IRON_INGOT));
                        p.getInventory().setItem(40, backpack("gold_backpack", 4, "Parity Backpack 4", Items.GOLD_INGOT));
                        p.inventoryMenu.broadcastChanges();
                    });
                    next(15);
                }
                case 11 -> {
                    BackpackCatalogService.invalidate();
                    carried = BackpackCatalogService.allCarried(mc.player);
                    require(carried.size() == 4, "main/offhand/chest backpack discovery");
                    var catalog = BackpackDiscovery.scan(mc.player);
                    require(catalog.entries().size() == 4, "catalog traverses inventory-provider API");
                    for (var entry : catalog.entries()) {
                        require(BackpackDiscovery.resolveTarget(mc.player, entry.target()).orElseThrow().uuid().equals(entry.uuid()),
                                "catalog resolves exact slot target");
                        require(BackpackDiscovery.findByIdentity(mc.player, entry.uuid().orElseThrow()).orElseThrow().target().equals(entry.target()),
                                "catalog resolves backpack UUID");
                    }
                    int[] visits = {0};
                    BackpackInventoryAccess.runOnBackpacks(mc.player, (stack, handler, identifier, slot) -> {
                        visits[0]++;
                        return true;
                    });
                    require(visits[0] == 1, "inventory-provider preserves early termination");
                    // Stale target cancellation check (vanished bag opens nothing & dismisses context menu)
                    BackpackEntry stale = new BackpackEntry(
                            new BackpackTarget("main", "", 22),
                            Optional.of(new UUID(999, 999)), false,
                            ItemStack.EMPTY, Component.literal("Vanished"), 0, StorageLayout.NONE);
                    require(!BackpackOpenCoordinator.openBackpack(stale), "stale open returns false");
                    require(mc.screen instanceof InventoryScreen, "stale target cancels cleanly");
                    Screen invBeforeMenu = mc.screen;
                    BackpackTabContextMenu staleMenu = new BackpackTabContextMenu(invBeforeMenu, stale, 20, 20);
                    mc.setScreen(staleMenu);
                    ((Button) staleMenu.children().get(0)).onPress();
                    require(mc.screen == invBeforeMenu, "stale context menu open dismisses back to parent");
                    assertRow(4);
                    capture("01-inventory");
                    onServer(() -> {
                        serverPlayer().inventoryMenu.getSlot(1).set(new ItemStack(Items.OAK_PLANKS, 3));
                        serverPlayer().inventoryMenu.setCarried(new ItemStack(Items.DIAMOND, 2));
                        serverPlayer().inventoryMenu.broadcastChanges();
                    });
                    next(15);
                }
                case 12 -> {
                    openTab(mc.player, 0);
                    next(15);
                }
                case 13 -> {
                    require(mc.screen instanceof BackpackScreen, "backpack payload opens exact container");
                    require(isTabActive(mc.screen, mc.player, 0), "active UUID highlight");
                    var visible0 = BackpackCatalogService.visible(mc.player).get(0);
                    var expectedMarker0 = expectedMarker(visible0.uuid().orElseThrow());
                    require(mc.player.containerMenu.slots.stream().anyMatch(s -> s.getItem().is(expectedMarker0)),
                            "marker item verified inside first backpack container");
                    onServer(() -> {
                        require(serverPlayer().getInventory().countItem(Items.OAK_PLANKS) == 3, "crafting inputs returned before open");
                        require(serverPlayer().getInventory().countItem(Items.DIAMOND) == 2, "carried stack returned before open");
                    });
                    assertRow(4);
                    if (HostManager.activeHost() == HostKind.LEGENDARY_TABS) {
                        require(LtSmokeHelper.countReturnTabs(mc.screen) == 1, "single return tab");
                    }
                    capture("02-backpack");
                    openMenu = mc.player.containerMenu.containerId;
                    openTab(mc.player, 1);
                    next(15);
                }
                case 14 -> {
                    require(mc.screen instanceof BackpackScreen && mc.player.containerMenu.containerId != openMenu,
                            "backpack-to-backpack transition");
                    require(isTabActive(mc.screen, mc.player, 1), "second UUID active");
                    var visible1 = BackpackCatalogService.visible(mc.player).get(1);
                    var expectedMarker1 = expectedMarker(visible1.uuid().orElseThrow());
                    require(mc.player.containerMenu.slots.stream().anyMatch(s -> s.getItem().is(expectedMarker1)),
                            "marker item verified inside second backpack container");
                    BackpackOpenCoordinator.openInventoryFromBackpack(mc.player);
                    next(15);
                }
                case 15 -> {
                    require(mc.screen instanceof InventoryScreen, "return to inventory");
                    onServer(() -> require(serverPlayer().containerMenu == serverPlayer().inventoryMenu, "server container closed"));
                    exerciseDrag(mc, true);
                    BackpackTabPreferences.resetOrder();
                    BackpackTabPreferences.reorderVisible(carried.get(3).uuid().orElseThrow(), 0,
                            carried.stream().map(d -> d.uuid().orElseThrow()).toList());
                    BackpackTabPreferences.setHidden(carried.get(1).uuid().orElseThrow(), true);
                    onServer(() -> {
                        ItemStack s = serverPlayer().getInventory().getItem(0);
                        s.setHoverName(Component.literal("Dyed Rename"));
                        s.getCapability(CapabilityBackpackWrapper.BACKPACK_WRAPPER_CAPABILITY).ifPresent(w -> w.setColors(0x1188EE, 0xFF5500));
                        serverPlayer().inventoryMenu.broadcastChanges();
                    });
                    next(20);
                }
                case 16 -> {
                    assertRow(3);
                    require(BackpackCatalogService.visible(mc.player).get(0).uuid().equals(carried.get(3).uuid()),
                            "ordered/hidden row refreshed in place");
                    require(BackpackCatalogService.allCarried(mc.player).stream()
                            .anyMatch(e -> e.displayName().getString().equals("Dyed Rename")),
                            "live rename reflected in catalog");
                    parent = mc.screen;
                    rightClickFirstTab(parent);
                    require(mc.screen instanceof BackpackTabContextMenu, "right-click event opens context menu");
                    next(10);
                }
                case 17 -> {
                    capture("03-context-menu");
                    mc.screen.mouseClicked(0, 0, 0);
                    require(mc.screen == parent, "context menu dismissal restores parent");
                    openSettings(mc.player);
                    next(10);
                }
                case 18 -> {
                    require(mc.screen instanceof BackpackSettingsScreen, "settings opens");
                    assertRow(3);
                    require(hasSettingsTab(mc.screen), "settings tab visible on settings screen");
                    for (var child : mc.screen.children()) {
                        if (child instanceof Button button && button.getWidth() > 40) {
                            require(mc.font.width(button.getMessage()) <= button.getWidth() - 6, "settings button label fits");
                        }
                    }
                    capture("04-settings");
                    // Exercise live Max Tabs cap inside Settings
                    require(BackpackTabPreferences.setMaxBackpackTabs(2), "maxBackpackTabs updated to 2");
                    mc.screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                    require(BackpackCatalogService.visible(mc.player).size() == 2
                                    && BackpackCatalogService.orderedVisible(mc.player).size() == 3,
                            "maxBackpackTabs caps visible strip while preserving orderedVisible");
                    assertRow(2);
                    require(BackpackTabPreferences.setMaxBackpackTabs(0), "maxBackpackTabs reset to All");
                    mc.screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                    assertRow(3);
                    mc.screen.keyPressed(256, 0, 0);
                    require(mc.screen == parent, "settings escape restores parent");
                    BackpackTabPreferences.setSettingsTabHidden(true);
                    mc.screen.resize(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                    require(!hasSettingsTab(mc.screen), "hide gear");
                    BackpackTabPreferences.setSettingsTabHidden(false);
                    BackpackTabPreferences.resetOrder();
                    BackpackTabPreferences.setHidden(carried.get(1).uuid().orElseThrow(), false);
                    openTab(mc.player, 0);
                    next(15);
                }
                case 19 -> {
                    require(mc.screen instanceof BackpackScreen, "backpack opens before settings transition");
                    openSettings(mc.player);
                    next(10);
                }
                case 20 -> {
                    require(mc.screen instanceof BackpackSettingsScreen, "settings opens from backpack");
                    assertRow(4);
                    require(hasSettingsTab(mc.screen), "settings tab visible when opened from backpack");
                    onServer(() -> require(serverPlayer().containerMenu == serverPlayer().inventoryMenu,
                            "backpack server container closed before settings"));
                    mc.screen.keyPressed(256, 0, 0);
                    next(15);
                }
                case 21 -> {
                    require(mc.screen instanceof BackpackScreen, "escaping settings opened from backpack reopens backpack");
                    // P0-2: vanished returnBackpack on Settings Esc falls back to InventoryScreen cleanly
                    openSettings(mc.player);
                    onServer(() -> clearAllBags(serverPlayer()));
                    next(15);
                }
                case 22 -> {
                    require(mc.screen instanceof BackpackSettingsScreen, "settings open before vanished-return escape");
                    mc.screen.keyPressed(256, 0, 0);
                    require(mc.screen instanceof InventoryScreen, "vanished returnBackpack escapes to InventoryScreen");
                    // P0-1: non-inventory AbstractContainerScreen parent escapes to InventoryScreen (not closed container)
                    var dummyContainer = new DummyContainerScreen(mc.player.getInventory());
                    mc.setScreen(new BackpackSettingsScreen(dummyContainer));
                    mc.screen.keyPressed(256, 0, 0);
                    require(mc.screen instanceof InventoryScreen, "non-inventory container parent escapes to InventoryScreen");
                    onServer(() -> {
                        ServerPlayer p = serverPlayer();
                        clearAllBags(p);
                        for (int i = 0; i < 10; i++) {
                            p.getInventory().setItem(i, backpack("backpack", 20 + i, "Page Pack " + i));
                        }
                        p.inventoryMenu.broadcastChanges();
                    });
                    next(15);
                }
                case 23 -> {
                    BackpackCatalogService.invalidate();
                    require(BackpackCatalogService.visible(mc.player).size() == 10, "10 carried bags discovered");
                    if (HostManager.activeHost() == HostKind.MOD_TABS) {
                        ModTabsSmokeHelper.ensureMaxTabsPerPageForTest(mc, 8);
                    }
                    mc.setScreen(new InventoryScreen(mc.player));
                    next(15);
                }
                case 24 -> {
                    int page1Buttons = countBackpackButtons(mc.screen);
                    require(page1Buttons > 0 && page1Buttons <= 8, "page 1 bounded cleanly (" + page1Buttons + ")");
                    require(hasNextPageButton(mc.screen), "pagination next button visible for >8 bags");
                    nextPage(mc.screen);
                    next(10);
                }
                case 25 -> {
                    int page2Buttons = countBackpackButtons(mc.screen);
                    require(page2Buttons >= 2 && page2Buttons <= 8, "page 2 shows remaining backpacks (" + page2Buttons + ")");
                    capture("05-ten-bags-page2");
                    exerciseDrag(mc, false);
                    if (HostManager.activeHost() == HostKind.MOD_TABS) {
                        ModTabsSmokeHelper.clickFirstVisibleBackpackTab(mc);
                        next(15);
                    } else {
                        next(1);
                    }
                }
                case 26 -> {
                    if (HostManager.activeHost() == HostKind.MOD_TABS) {
                        require(mc.screen instanceof BackpackScreen, "Mod Tabs page-2 left-click opens backpack");
                        require(ModTabsSmokeHelper.firstVisibleBackpackIndex(mc.screen) > 0,
                                "Mod Tabs page-2 left-click preserves page offset on opened BackpackScreen");
                        BackpackOpenCoordinator.openInventoryFromBackpack(mc.player);
                    }
                    onServer(() -> {
                        ServerPlayer p = serverPlayer();
                        clearAllBags(p);
                        for (int i = 0; i < 4; i++) {
                            p.getInventory().setItem(i, backpack("backpack", 1 + i, "Parity Backpack " + (1 + i)));
                        }
                        p.inventoryMenu.broadcastChanges();
                    });
                    registerSecondaryScreen(RegisteredScreen.class);
                    mc.setScreen(new RegisteredScreen());
                    next(15);
                }
                case 27 -> {
                    assertRow(4);
                    require(hasSettingsTab(mc.screen), "tabs attach to additional host screens");
                    mc.setScreen(new UnregisteredScreen());
                    require(!hasAnyTabButton(mc.screen), "unregistered screens unaffected");
                    var toggleKey = InputConstants.Type.KEYSYM.getOrCreate(79);
                    var openKey = InputConstants.Type.KEYSYM.getOrCreate(80);
                    KeyBindings.TOGGLE_SETTINGS_TAB.setKey(toggleKey);
                    KeyBindings.OPEN_SETTINGS.setKey(openKey);
                    KeyMapping.resetMapping();
                    // P1-3: Unregistered non-container screen must ignore TOGGLE_SETTINGS_TAB
                    var ignoredKey = new ScreenEvent.KeyPressed.Pre(mc.screen, toggleKey.getValue(), 0, 0);
                    MinecraftForge.EVENT_BUS.post(ignoredKey);
                    require(!ignoredKey.isCanceled() && !BackpackTabPreferences.isSettingsTabHidden(),
                            "toggle keybind ignored on non-container screen");
                    // P1-3: InventoryScreen handles TOGGLE_SETTINGS_TAB live via ScreenEvent.KeyPressed.Pre
                    mc.setScreen(new InventoryScreen(mc.player));
                    var hideKey = new ScreenEvent.KeyPressed.Pre(mc.screen, toggleKey.getValue(), 0, 0);
                    MinecraftForge.EVENT_BUS.post(hideKey);
                    require(hideKey.isCanceled() && BackpackTabPreferences.isSettingsTabHidden(),
                            "toggle settings keybind hides gear live on InventoryScreen");
                    var showKey = new ScreenEvent.KeyPressed.Pre(mc.screen, toggleKey.getValue(), 0, 0);
                    MinecraftForge.EVENT_BUS.post(showKey);
                    require(showKey.isCanceled() && !BackpackTabPreferences.isSettingsTabHidden(),
                            "toggle settings keybind restores gear live on InventoryScreen");
                    // Also verify OPEN_SETTINGS keybind opens Settings from an open BackpackScreen and returns on second press
                    openTab(mc.player, 0);
                    next(15);
                }
                case 28 -> {
                    require(mc.screen instanceof BackpackScreen, "backpack open before OPEN_SETTINGS in-screen check");
                    var openKey = InputConstants.Type.KEYSYM.getOrCreate(80);
                    KeyBindings.OPEN_SETTINGS.setKey(openKey);
                    KeyMapping.resetMapping();
                    var openFromBag = new ScreenEvent.KeyPressed.Pre(mc.screen, openKey.getValue(), 0, 0);
                    MinecraftForge.EVENT_BUS.post(openFromBag);
                    require(openFromBag.isCanceled() && mc.screen instanceof BackpackSettingsScreen,
                            "OPEN_SETTINGS opens BackpackSettingsScreen live from BackpackScreen");
                    next(10);
                }
                case 29 -> {
                    onServer(() -> require(serverPlayer().containerMenu == serverPlayer().inventoryMenu,
                            "OPEN_SETTINGS closed server BackpackContainer cleanly"));
                    var openKey = InputConstants.Type.KEYSYM.getOrCreate(80);
                    var closeSettingsViaKey = new ScreenEvent.KeyPressed.Pre(mc.screen, openKey.getValue(), 0, 0);
                    MinecraftForge.EVENT_BUS.post(closeSettingsViaKey);
                    next(15);
                }
                case 30 -> {
                    require(mc.screen instanceof BackpackScreen,
                            "pressing OPEN_SETTINGS again inside Settings reopens return BackpackScreen");
                    BackpackOpenCoordinator.openInventoryFromBackpack(mc.player);
                    var openKey = InputConstants.Type.KEYSYM.getOrCreate(80);
                    mc.setScreen(null);
                    KeyMapping.click(openKey);
                    KeyBindings.pollKeys();
                    require(mc.screen instanceof BackpackSettingsScreen, "open settings keybind from gameplay");
                    mc.options.guiScale().set(mc.getWindow().getHeight() < 580 ? 2 : 4);
                    mc.resizeDisplay();
                    next(10);
                }
                case 31 -> {
                    capture("06-settings-large-gui-scale");
                    PreferencesStorage.flushNow();
                    Path file = mc.gameDirectory.toPath().resolve("config/sophisticatedtab/tab_preferences.json");
                    require(Files.exists(file), "preferences flushed to disk");
                    require(PreferencesCodec.parse(Files.readString(file)).state().profiles().size() >= 1,
                            "world profile persisted");
                    LOG.info("CLIENT_PARITY_SMOKE_PASS host={}", HostManager.activeHost());
                    phase = -1;
                    mc.stop();
                }
                default -> throw new AssertionError("Unknown phase " + phase);
            }
        } catch (Throwable failure) {
            LOG.error("CLIENT_PARITY_SMOKE_FAIL phase=" + phase, failure);
            phase = -1;
            mc.stop();
        }
    }

    private static void runMissingHostPhases(Minecraft mc) throws Exception {
        switch (phase) {
            case 1 -> {
                onServer(() -> {
                    ServerPlayer p = serverPlayer();
                    clearAllBags(p);
                    p.getInventory().setItem(0, backpack("backpack", 1, "Dormant Pack"));
                    p.inventoryMenu.broadcastChanges();
                });
                mc.setScreen(new InventoryScreen(mc.player));
                next(15);
            }
            case 2 -> {
                require(HostManager.activeHost() == HostKind.NONE, "host selector reports NONE when no tab host present");
                require(BackpackDiscovery.scan(mc.player).entries().size() == 1, "discovery still works cleanly in dormant mode");
                capture("01-missing-host-dormant");
                LOG.info("CLIENT_PARITY_SMOKE_PASS host=NONE");
                phase = -1;
                mc.stop();
            }
            default -> throw new AssertionError("Unknown missing-host phase " + phase);
        }
    }

    private static ItemStack backpack(String name, int number, String title) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("sophisticatedbackpacks", name)));
        stack.getCapability(CapabilityBackpackWrapper.BACKPACK_WRAPPER_CAPABILITY)
                .orElseThrow(() -> new AssertionError("Backpack capability missing"))
                .setContentsUuid(new UUID(42, number));
        stack.getCapability(CapabilityBackpackWrapper.BACKPACK_WRAPPER_CAPABILITY)
                .orElseThrow(() -> new AssertionError("Backpack capability missing"))
                .setColors(number * 0x223344, 0xDDAA33);
        stack.setHoverName(Component.literal(title));
        return stack;
    }

    private static ItemStack backpack(String name, int number, String title, net.minecraft.world.item.Item marker) {
        ItemStack stack = backpack(name, number, title);
        stack.getCapability(CapabilityBackpackWrapper.BACKPACK_WRAPPER_CAPABILITY)
                .ifPresent(w -> w.getInventoryHandler().setStackInSlot(0, new ItemStack(marker)));
        return stack;
    }

    private static net.minecraft.world.item.Item expectedMarker(UUID uuid) {
        if (uuid.equals(new UUID(42, 1))) return Items.EMERALD;
        if (uuid.equals(new UUID(42, 2))) return Items.AMETHYST_SHARD;
        if (uuid.equals(new UUID(42, 3))) return Items.IRON_INGOT;
        if (uuid.equals(new UUID(42, 4))) return Items.GOLD_INGOT;
        throw new AssertionError("Unexpected UUID for marker lookup: " + uuid);
    }

    private static ItemStack uninitializedBackpack(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("sophisticatedbackpacks", name)));
    }

    private static boolean hasLinkedStorageClasses() {
        try {
            Class.forName("net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageStackData");
            Class.forName("net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageEndpointData");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void unlinkStack(ItemStack stack) {
        try {
            Class<?> lifecycleCls = Class.forName("net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageStackLifecycle");
            lifecycleCls.getMethod("clear", ItemStack.class).invoke(null, stack);
            require(LinkedStorageAccess.readEndpointUuid(stack).isEmpty(), "unlinked stack cleared endpoint UUID cleanly");
        } catch (Exception e) {
            throw new RuntimeException("Failed to unlink stack", e);
        }
    }

    private static ItemStack linkExistingSecondary(ServerPlayer player, ItemStack primary, ItemStack secondary) {
        try {
            ItemStack linker = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("sophisticatedcore", "ender_linker")));
            Class<?> svcCls = Class.forName("net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageService");
            Method linkMethod = svcCls.getMethod("link", net.minecraft.server.level.ServerLevel.class, ItemStack.class, ItemStack.class);
            boolean linkedPrimary = (boolean) linkMethod.invoke(null, player.serverLevel(), linker, primary);
            require(linkedPrimary, "LinkedStorageService.link bound primary backpack cleanly");
            boolean linkedSecondary = (boolean) linkMethod.invoke(null, player.serverLevel(), linker, secondary);
            require(linkedSecondary, "LinkedStorageService.link bound secondary backpack cleanly");
            require(LinkedStorageAccess.readEndpointUuid(primary).isPresent()
                            && LinkedStorageAccess.readEndpointUuid(secondary).isPresent(),
                    "linked endpoint UUIDs readable on both linked stacks");
            return secondary;
        } catch (Exception e) {
            throw new RuntimeException("Failed to link existing secondary backpack", e);
        }
    }

    private static void clearAllBags(ServerPlayer player) {
        player.getInventory().clearContent();
        if (ModList.get().isLoaded("accessories")) {
            clearAccessoriesBack(player);
        }
        if (ModList.get().isLoaded("curios")) {
            clearCuriosBack(player);
        }
        player.inventoryMenu.broadcastChanges();
    }

    private static void equipBackSlot(ServerPlayer player, ItemStack stack) {
        if (ModList.get().isLoaded("accessories")) {
            setAccessoriesBack(player, stack);
        } else if (ModList.get().isLoaded("curios")) {
            setCuriosBack(player, stack);
        }
    }

    private static void setAccessoriesBack(ServerPlayer player, ItemStack stack) {
        try {
            Class<?> capCls = Class.forName("io.wispforest.accessories.api.AccessoriesCapability");
            Object cap = capCls.getMethod("get", LivingEntity.class).invoke(null, player);
            @SuppressWarnings("unchecked")
            var containers = (java.util.Map<String, Object>) capCls.getMethod("getContainers").invoke(cap);
            Object back = containers.get("back");
            Object inv = back.getClass().getMethod("getAccessories").invoke(back);
            inv.getClass().getMethod("setItem", int.class, ItemStack.class).invoke(inv, 0, stack);
        } catch (Exception e) {
            throw new RuntimeException("Failed setting Accessories back slot", e);
        }
    }

    private static void clearAccessoriesBack(ServerPlayer player) {
        setAccessoriesBack(player, ItemStack.EMPTY);
    }

    private static void setCuriosBack(ServerPlayer player, ItemStack stack) {
        try {
            Class<?> apiCls = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            var invOpt = (net.minecraftforge.common.util.LazyOptional<?>) apiCls
                    .getMethod("getCuriosInventory", LivingEntity.class).invoke(null, player);
            Object handler = invOpt.resolve().orElseThrow();
            handler.getClass().getMethod("setEquippedCurio", String.class, int.class, ItemStack.class)
                    .invoke(handler, "back", 0, stack);
        } catch (Exception e) {
            throw new RuntimeException("Failed setting Curios back slot", e);
        }
    }

    private static void clearCuriosBack(ServerPlayer player) {
        setCuriosBack(player, ItemStack.EMPTY);
    }

    private static void assertRow(int backpacks) {
        Screen screen = Minecraft.getInstance().screen;
        require(countBackpackButtons(screen) == backpacks, "per-backpack buttons: " + backpacks);
        require(!hasNativeDuplicate(screen), "native duplicate suppressed");
    }

    private static int countBackpackButtons(Screen screen) {
        return HostManager.activeHost() == HostKind.MOD_TABS
                ? ModTabsSmokeHelper.countBackpackButtons(screen)
                : LtSmokeHelper.countBackpackButtons(screen);
    }

    private static boolean hasNativeDuplicate(Screen screen) {
        return HostManager.activeHost() == HostKind.MOD_TABS
                ? ModTabsSmokeHelper.hasNativeDuplicate(screen)
                : LtSmokeHelper.hasNativeDuplicate(screen);
    }

    private static boolean hasSettingsTab(Screen screen) {
        return HostManager.activeHost() == HostKind.MOD_TABS
                ? ModTabsSmokeHelper.hasSettingsTab(screen)
                : LtSmokeHelper.hasSettingsTab(screen);
    }

    private static boolean hasAnyTabButton(Screen screen) {
        return HostManager.activeHost() == HostKind.MOD_TABS
                ? ModTabsSmokeHelper.hasAnyTabButton(screen)
                : LtSmokeHelper.hasAnyTabButton(screen);
    }

    private static boolean hasNextPageButton(Screen screen) {
        return HostManager.activeHost() == HostKind.MOD_TABS
                ? ModTabsSmokeHelper.hasNextPageButton(screen)
                : LtSmokeHelper.hasNextPageButton(screen);
    }

    private static void nextPage(Screen screen) {
        if (HostManager.activeHost() == HostKind.MOD_TABS) {
            ModTabsSmokeHelper.nextPage(screen);
        } else {
            LtSmokeHelper.nextPage(screen);
        }
    }

    private static void openTab(net.minecraft.world.entity.player.Player player, int index) {
        if (HostManager.activeHost() == HostKind.MOD_TABS) {
            ModTabsSmokeHelper.openBackpackTab(player, index);
        } else {
            LtSmokeHelper.openBackpackTab(player, index);
        }
    }

    private static boolean isTabActive(Screen screen, net.minecraft.world.entity.player.Player player, int index) {
        return HostManager.activeHost() == HostKind.MOD_TABS
                ? ModTabsSmokeHelper.isBackpackTabActive(screen, player, index)
                : LtSmokeHelper.isBackpackTabActive(screen, index);
    }

    private static void openSettings(net.minecraft.world.entity.player.Player player) {
        if (HostManager.activeHost() == HostKind.MOD_TABS) {
            ModTabsSmokeHelper.openSettings(player);
        } else {
            LtSmokeHelper.openSettings(player);
        }
    }

    private static void rightClickFirstTab(Screen screen) {
        if (HostManager.activeHost() == HostKind.MOD_TABS) {
            ModTabsSmokeHelper.rightClickFirstBackpackTab(screen);
        } else {
            LtSmokeHelper.rightClickFirstBackpackTab(screen);
        }
    }

    private static void registerSecondaryScreen(Class<? extends Screen> cls) {
        if (HostManager.activeHost() == HostKind.MOD_TABS) {
            ModTabsSmokeHelper.registerSecondaryScreen(cls);
        } else {
            LtSmokeHelper.registerSecondaryScreen(cls);
        }
    }

    private static void exerciseDrag(Minecraft mc, boolean expectLastGlobal) {
        if (HostManager.activeHost() == HostKind.MOD_TABS) {
            ModTabsSmokeHelper.dragFirstBeyondLast(mc, expectLastGlobal);
        } else {
            LtSmokeHelper.dragFirstBeyondLast(mc, expectLastGlobal);
        }
    }

    private static ServerPlayer serverPlayer() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
    }

    private static void onServer(Runnable action) {
        Minecraft.getInstance().getSingleplayerServer().submit(action).join();
    }

    private static void next(int ticksWait) {
        phase++;
        cooldown = ticksWait;
    }

    static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        LOG.info("PASS: {}", message);
    }

    private static void capture(String name) throws Exception {
        Minecraft mc = Minecraft.getInstance();
        Path dir = mc.gameDirectory.toPath().resolve("screenshots");
        Files.createDirectories(dir);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(dir.resolve(name + ".png"));
        }
    }

    private static final class RegisteredScreen extends Screen {
        private RegisteredScreen() { super(Component.literal("Registered integration fixture")); }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    private static final class UnregisteredScreen extends Screen {
        private UnregisteredScreen() { super(Component.literal("Unregistered integration fixture")); }
    }

    private static final class DummyContainerScreen extends AbstractContainerScreen<ChestMenu> {
        private DummyContainerScreen(Inventory inventory) {
            super(ChestMenu.threeRows(99, inventory), inventory, Component.literal("Dummy Container"));
        }

        @Override
        protected void renderBg(GuiGraphics gui, float partialTick, int mouseX, int mouseY) {}
    }
}
