package dev.otectus.sophisticatedtab.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import dev.otectus.sophisticatedtab.client.host.HostManager;
import dev.otectus.sophisticatedtab.client.prefs.BackpackTabPreferences;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

// Keybinds registered on the mod bus. In-world presses are polled from
// ClientBootstrap's tick listener; in-screen presses of TOGGLE_SETTINGS_TAB are
// handled via ScreenEvent.KeyPressed.Pre because vanilla KeyboardHandler skips
// KeyMapping.click() whenever mc.screen != null.
public final class KeyBindings {

    private static final String SC_TEXT_BOX_CLASS =
            "net.p3pp3rf1y.sophisticatedcore.client.gui.controls.TextBox";

    public static final KeyMapping OPEN_SETTINGS = new KeyMapping(
            "key.sophisticatedtab.openSettings",
            InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(),
            "key.categories.sophisticatedtab");

    public static final KeyMapping TOGGLE_SETTINGS_TAB = new KeyMapping(
            "key.sophisticatedtab.toggleSettingsTab",
            InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(),
            "key.categories.sophisticatedtab");

    private KeyBindings() {}

    @SubscribeEvent
    public static void onRegister(RegisterKeyMappingsEvent event) {
        event.register(OPEN_SETTINGS);
        event.register(TOGGLE_SETTINGS_TAB);
    }

    // Called once per client tick from ClientBootstrap. consumeClick drains the
    // press buffer so a held key fires once per press, not once per tick.
    public static void pollKeys() {
        Minecraft mc = Minecraft.getInstance();
        while (OPEN_SETTINGS.consumeClick()) {
            if (mc.screen == null && mc.player != null) {
                mc.setScreen(new BackpackSettingsScreen(null));
            }
        }
        while (TOGGLE_SETTINGS_TAB.consumeClick()) {
            if (mc.player != null && isToggleScreenAllowed(mc.screen)) {
                toggleSettingsTab(mc.screen);
            }
        }
    }

    // Registered on the Forge gameplay bus by ClientBootstrap so both recovery
    // keybinds work live while InventoryScreen, BackpackScreen, Settings, or
    // another container screen is open.
    public static void onScreenKeyPressedPre(ScreenEvent.KeyPressed.Pre event) {
        if (OPEN_SETTINGS.isUnbound() && TOGGLE_SETTINGS_TAB.isUnbound()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        InputConstants.Key key = InputConstants.getKey(event.getKeyCode(), event.getScanCode());
        Screen screen = event.getScreen();
        if (!OPEN_SETTINGS.isUnbound() && OPEN_SETTINGS.isActiveAndMatches(key)) {
            if (screen instanceof BackpackSettingsScreen settingsScreen) {
                settingsScreen.onClose();
                event.setCanceled(true);
                return;
            }
            if (isOpenSettingsScreenAllowed(screen)) {
                BackpackSettingsScreen next = new BackpackSettingsScreen(screen);
                BackpackOpenCoordinator.prepareForStandaloneScreen();
                mc.setScreen(next);
                event.setCanceled(true);
            }
            return;
        }
        if (TOGGLE_SETTINGS_TAB.isUnbound() || !TOGGLE_SETTINGS_TAB.isActiveAndMatches(key)) {
            return;
        }
        if (!isToggleScreenAllowed(screen)) {
            return;
        }
        toggleSettingsTab(screen);
        event.setCanceled(true);
    }

    private static boolean isOpenSettingsScreenAllowed(Screen screen) {
        if (screen == null || HostManager.isHostEditing(screen)) {
            return false;
        }
        if (!(screen instanceof AbstractContainerScreen<?>)) {
            return false;
        }
        return !isTextInputFocused(screen.getFocused());
    }

    private static void toggleSettingsTab(Screen activeScreen) {
        BackpackTabPreferences.setSettingsTabHidden(!BackpackTabPreferences.isSettingsTabHidden());
        HostManager.requestRefresh();
        if (activeScreen instanceof BackpackSettingsScreen settingsScreen) {
            settingsScreen.onExternalPreferencesChanged();
        }
    }

    static boolean isToggleScreenAllowed(Screen screen) {
        if (screen == null) {
            return true;
        }
        if (HostManager.isHostEditing(screen)) {
            return false;
        }
        if (screen instanceof BackpackSettingsScreen) {
            return true;
        }
        if (!(screen instanceof AbstractContainerScreen<?>)) {
            return false;
        }
        return !isTextInputFocused(screen.getFocused());
    }

    private static boolean isTextInputFocused(GuiEventListener focused) {
        if (focused == null) {
            return false;
        }
        if (focused instanceof EditBox editBox) {
            return editBox.canConsumeInput();
        }
        for (Class<?> c = focused.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            if (SC_TEXT_BOX_CLASS.equals(c.getName())) {
                return true;
            }
        }
        return false;
    }
}
