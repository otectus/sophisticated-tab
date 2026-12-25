package dev.otectus.sophisticatedtab.client.compat.modtabs;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import dev.otectus.sophisticatedtab.client.prefs.BackpackTabPreferences;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import vodmordia.modtabs.api.tabs_menu.TabBase;
import vodmordia.modtabs.api.tabs_menu.TabRenderer;

public final class ModTabsSettingsTab extends TabBase {

    private static final Identifier ICON =
            Identifier.fromNamespaceAndPath("sophisticatedtab", "textures/gui/settings.png");

    @Override
    public void openTargetScreen(Player player) {
        Minecraft mc = Minecraft.getInstance();
        Screen current = mc.gui.screen();
        if (current instanceof BackpackSettingsScreen) {
            return;
        }
        BackpackSettingsScreen next = new BackpackSettingsScreen(current);
        BackpackOpenCoordinator.prepareForStandaloneScreen();
        mc.gui.setScreen(next);
    }

    @Override
    public boolean isEnabled(Player player) {
        return !BackpackTabPreferences.isSettingsTabHidden();
    }

    @Override
    public void initTabOnScreens() {
        // Contributed dynamically by ModTabsBackpackProvider.
    }

    @Override
    public void render(GuiGraphicsExtractor gui, int x, int y, boolean hover) {
        TabRenderer.builder()
                .withBackground()
                .withTextureIcon(ICON, 5, 4, 18, 18)
                .render(gui, x, y, hover, false);
    }

    @Override
    protected void renderInverted(GuiGraphicsExtractor gui, int x, int y, boolean hover) {
        TabRenderer.builder()
                .withBackground()
                .withTextureIcon(ICON, 5, 4, 18, 18)
                .render(gui, x, y, hover, true);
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
