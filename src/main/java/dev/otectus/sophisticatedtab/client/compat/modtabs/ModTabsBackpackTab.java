package dev.otectus.sophisticatedtab.client.compat.modtabs;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.catalog.BackpackEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import vodmordia.modtabs.api.tabs_menu.TabBase;
import vodmordia.modtabs.api.tabs_menu.TabRenderer;

public final class ModTabsBackpackTab extends TabBase {

    private final BackpackEntry entry;
    private final int visualIndex;

    public ModTabsBackpackTab(BackpackEntry entry, int visualIndex) {
        this.entry = entry;
        this.visualIndex = visualIndex;
    }

    public BackpackEntry entry() {
        return entry;
    }

    public int visualIndex() {
        return visualIndex;
    }

    @Override
    public void openTargetScreen(Player player) {
        BackpackOpenCoordinator.openBackpack(entry);
    }

    @Override
    public boolean isEnabled(Player player) {
        return true;
    }

    @Override
    public void initTabOnScreens() {
        // Contributed dynamically by ModTabsBackpackProvider.
    }

    @Override
    public void render(GuiGraphicsExtractor gui, int x, int y, boolean hover) {
        TabRenderer.builder()
                .withBackground()
                .withItemIcon(entry.icon(), 5, 4)
                .render(gui, x, y, hover, false);
    }

    @Override
    protected void renderInverted(GuiGraphicsExtractor gui, int x, int y, boolean hover) {
        TabRenderer.builder()
                .withBackground()
                .withItemIcon(entry.icon(), 5, 4)
                .render(gui, x, y, hover, true);
    }

    @Override
    public boolean isCurrentlyUsed(Screen currentScreen) {
        Player player = Minecraft.getInstance().player;
        return player != null && BackpackCatalogService.isEntryActive(entry, currentScreen, player);
    }

    @Override
    public Component getTooltip() {
        return entry.displayName();
    }
}
