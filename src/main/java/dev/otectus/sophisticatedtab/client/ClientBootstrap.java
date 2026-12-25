package dev.otectus.sophisticatedtab.client;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.compat.legendarytabs.LegendaryTabsHost;
import dev.otectus.sophisticatedtab.client.compat.modtabs.ModTabsHost;
import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import dev.otectus.sophisticatedtab.client.gui.theme.GuiThemeLoader;
import dev.otectus.sophisticatedtab.client.host.HostManager;
import dev.otectus.sophisticatedtab.client.host.HostSelector;
import dev.otectus.sophisticatedtab.client.input.KeyBindings;
import dev.otectus.sophisticatedtab.client.prefs.PreferencesStorage;
import dev.otectus.sophisticatedtab.client.prefs.ProfileResolver;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Physical-client setup entrypoint. Deliberately imports zero optional-host
 * types so the unselected (or absent) host's classes are never loaded.
 */
public final class ClientBootstrap {
    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab");

    private ClientBootstrap() {}

    public static void registerModEvents(IEventBus modBus) {
        ModLoadingContext.get().registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> {
                    if (ModList.get().isLoaded("sophisticatedbackpacks")
                            && !(parent instanceof BackpackSettingsScreen)) {
                        BackpackOpenCoordinator.prepareForStandaloneScreen();
                    }
                    return new BackpackSettingsScreen(parent);
                }));
        modBus.addListener(ClientBootstrap::onClientSetup);
        modBus.addListener(ClientBootstrap::onRegisterReloadListeners);
        modBus.register(KeyBindings.class);
    }

    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new GuiThemeLoader());
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        ModList mods = ModList.get();
        boolean hasSophisticatedBackpacks = mods.isLoaded("sophisticatedbackpacks");
        if (!hasSophisticatedBackpacks) {
            LOG.warn("Skipping Sophisticated Tab setup because sophisticatedbackpacks is not loaded.");
            return;
        }

        boolean hasLegendaryTabs = mods.isLoaded("legendarytabs");
        boolean hasModTabs = mods.isLoaded("modtabs");
        HostSelector.Selection selection = HostSelector.select(
                hasLegendaryTabs, hasModTabs, System.getProperty("sophisticatedtab.host"));

        if (selection.bothPresent()) {
            LOG.warn(selection.detail());
        } else if (selection.selected() == dev.otectus.sophisticatedtab.client.host.HostKind.NONE) {
            LOG.warn("{} Install either Legendary Tabs or Mod Tabs to display backpack tabs.", selection.detail());
            HostManager.markMissingHostNoticePending();
        } else {
            LOG.info(selection.detail());
        }

        event.enqueueWork(PreferencesStorage::bootstrap);
        Runtime.getRuntime().addShutdownHook(
                new Thread(PreferencesStorage::shutdown, "sophisticatedtab-prefs-shutdown"));
        MinecraftForge.EVENT_BUS.register(ClientBootstrap.class);
        MinecraftForge.EVENT_BUS.addListener(KeyBindings::onScreenKeyPressedPre);

        switch (selection.selected()) {
            case LEGENDARY_TABS -> LegendaryTabsHost.install(event);
            case MOD_TABS -> ModTabsHost.install(event);
            case NONE -> HostManager.setActiveHost(dev.otectus.sophisticatedtab.client.host.HostKind.NONE, null);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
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
