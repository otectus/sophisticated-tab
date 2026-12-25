package dev.otectus.sophisticatedtab.client;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.compat.modtabs.ModTabsHost;
import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import dev.otectus.sophisticatedtab.client.gui.theme.GuiThemeLoader;
import dev.otectus.sophisticatedtab.client.host.HostKind;
import dev.otectus.sophisticatedtab.client.host.HostManager;
import dev.otectus.sophisticatedtab.client.host.HostSelector;
import dev.otectus.sophisticatedtab.client.input.KeyBindings;
import dev.otectus.sophisticatedtab.client.prefs.PreferencesStorage;
import dev.otectus.sophisticatedtab.client.prefs.ProfileResolver;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Physical-client setup entrypoint for NeoForge 26.1.2. Deliberately imports zero
 * optional-host types so absent host classes are never loaded in dormant mode.
 */
public final class ClientBootstrap {
    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab");

    private ClientBootstrap() {}

    public static void registerModEvents(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(
                IConfigScreenFactory.class,
                (modContainer, parent) -> {
                    if (ModList.get().isLoaded("sophisticatedbackpacks")
                            && !(parent instanceof BackpackSettingsScreen)) {
                        BackpackOpenCoordinator.prepareForStandaloneScreen();
                    }
                    return new BackpackSettingsScreen(parent);
                });
        modBus.addListener(ClientBootstrap::onClientSetup);
        modBus.addListener(ClientBootstrap::onAddReloadListeners);
        modBus.register(KeyBindings.class);
    }

    public static void onAddReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(
                Identifier.fromNamespaceAndPath("sophisticatedtab", "gui_theme"),
                new GuiThemeLoader());
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        ModList mods = ModList.get();
        boolean hasSophisticatedBackpacks = mods.isLoaded("sophisticatedbackpacks");
        if (!hasSophisticatedBackpacks) {
            LOG.warn("Skipping Sophisticated Tab setup because sophisticatedbackpacks is not loaded.");
            return;
        }

        boolean hasModTabs = mods.isLoaded("modtabs");
        HostSelector.Selection selection = HostSelector.select(
                false, hasModTabs, System.getProperty("sophisticatedtab.host"));

        if (selection.selected() == HostKind.NONE) {
            LOG.warn("{} Install Mod Tabs (Forked) 0.2.0+ (with MidnightLib 1.9.3+) to display backpack tabs.",
                    selection.detail());
            HostManager.markMissingHostNoticePending();
        } else {
            LOG.info(selection.detail());
        }

        event.enqueueWork(PreferencesStorage::bootstrap);
        Runtime.getRuntime().addShutdownHook(
                new Thread(PreferencesStorage::shutdown, "sophisticatedtab-prefs-shutdown"));
        NeoForge.EVENT_BUS.register(ClientBootstrap.class);
        NeoForge.EVENT_BUS.addListener(KeyBindings::onScreenKeyPressedPre);

        if (selection.selected() == HostKind.MOD_TABS) {
            ModTabsHost.install(event);
        } else {
            HostManager.setActiveHost(HostKind.NONE, null);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        HostManager.notifyMissingHostIfPending();
        BackpackCatalogService.nextEpoch();
        PreferencesStorage.tick();
        KeyBindings.pollKeys();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        PreferencesStorage.flushNow();
        ProfileResolver.invalidate();
        BackpackCatalogService.invalidate();
    }

    @SubscribeEvent
    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        ProfileResolver.invalidate();
        BackpackCatalogService.invalidate();
    }
}
