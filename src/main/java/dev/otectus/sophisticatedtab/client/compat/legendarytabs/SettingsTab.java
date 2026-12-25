package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import dev.otectus.sophisticatedtab.client.prefs.BackpackTabPreferences;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import sfiomn.legendarytabs.api.tabs_menu.TabBase;
import sfiomn.legendarytabs.api.tabs_menu.TabsMenu;

public final class SettingsTab extends TabBase {

    private static final ResourceLocation ICON =
            ResourceLocation.fromNamespaceAndPath("sophisticatedtab", "textures/gui/settings.png");

    private static final int TAB_PRIORITY = 100;
    private static final int VANILLA_INVENTORY_WIDTH = 176;
    private static final int VANILLA_INVENTORY_HEIGHT = 166;

    @Override
    public String getId() {
        return "sophisticatedtab_settings";
    }

    @Override
    public ResourceLocation getIconTexture() {
        return ICON;
    }

    @Override
    public boolean isEnabled(Player player) {
        return !BackpackTabPreferences.isSettingsTabHidden();
    }

    @Override
    public void openTargetScreen(Player player) {
        Minecraft mc = Minecraft.getInstance();
        Screen current = mc.screen;
        if (current instanceof BackpackSettingsScreen) {
            return;
        }
        BackpackSettingsScreen next = new BackpackSettingsScreen(current);
        BackpackOpenCoordinator.prepareForStandaloneScreen();
        mc.setScreen(next);
    }

    static int priority() {
        return TAB_PRIORITY;
    }

    @Override
    public void initTabOnScreens() {
        TabsMenu.addTabToScreen(this, InventoryScreen.class,
                p -> VANILLA_INVENTORY_WIDTH,
                p -> VANILLA_INVENTORY_HEIGHT,
                TAB_PRIORITY);
        TabsMenu.addTabToScreen(this, BackpackScreen.class,
                SophisticatedBackpacksSizing::getWidth,
                SophisticatedBackpacksSizing::getHeight,
                TAB_PRIORITY);
        TabsMenu.addTabToScreen(this, BackpackSettingsScreen.class,
                BackpackSettingsScreen::tabHostWidth,
                BackpackSettingsScreen::tabHostHeight,
                TAB_PRIORITY);
    }

    @Override
    public boolean isCurrentlyUsed(Screen currentScreen) {
        return currentScreen instanceof BackpackSettingsScreen;
    }

    @Override
    public Component getTooltip() {
        return Component.translatable("tooltip.sophisticatedtab.tab.settings");
    }
}
