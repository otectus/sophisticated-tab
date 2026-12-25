package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import java.util.List;
import java.util.Optional;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.catalog.BackpackEntry;
import dev.otectus.sophisticatedtab.client.gui.BackpackSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import sfiomn.legendarytabs.api.tabs_menu.TabBase;
import sfiomn.legendarytabs.api.tabs_menu.TabsMenu;

public final class BackpackTab extends TabBase {

    private static final ResourceLocation BLANK_ICON =
            ResourceLocation.fromNamespaceAndPath("sophisticatedtab", "textures/gui/blank_icon.png");

    private static final int ITEM_CENTERING_INSET = 1;
    private static final int BASE_PRIORITY = 20;
    private static final int VANILLA_INVENTORY_WIDTH = 176;
    private static final int VANILLA_INVENTORY_HEIGHT = 166;

    private final int index;

    public BackpackTab(int index) {
        this.index = index;
    }

    public int index() {
        return index;
    }

    @Override
    public String getId() {
        return "sophisticatedtab_backpack_" + index;
    }

    @Override
    public ResourceLocation getIconTexture() {
        return BLANK_ICON;
    }

    Optional<BackpackEntry> currentEntry(Player player) {
        List<BackpackEntry> visible = BackpackCatalogService.visible(player);
        return index < visible.size() ? Optional.of(visible.get(index)) : Optional.empty();
    }

    @Override
    public boolean isEnabled(Player player) {
        return currentEntry(player).isPresent();
    }

    @Override
    public void openTargetScreen(Player player) {
        currentEntry(player).ifPresent(BackpackOpenCoordinator::openBackpack);
    }

    int priority() {
        return BASE_PRIORITY;
    }

    @Override
    public void initTabOnScreens() {
        TabsMenu.addTabToScreen(this, InventoryScreen.class,
                p -> VANILLA_INVENTORY_WIDTH,
                p -> VANILLA_INVENTORY_HEIGHT,
                priority());
        TabsMenu.addTabToScreen(this, BackpackScreen.class,
                SophisticatedBackpacksSizing::getWidth,
                SophisticatedBackpacksSizing::getHeight,
                priority());
        TabsMenu.addTabToScreen(this, BackpackSettingsScreen.class,
                BackpackSettingsScreen::tabHostWidth,
                BackpackSettingsScreen::tabHostHeight,
                priority());
    }

    @Override
    public void render(GuiGraphics gui, int x, int y, boolean hover,
                       ResourceLocation buttonSkin, int iconOffsetX, int iconOffsetY) {
        super.render(gui, x, y, hover, buttonSkin, iconOffsetX, iconOffsetY);

        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        currentEntry(player).ifPresent(entry ->
                gui.renderItem(entry.icon(),
                        x + ICON_OFFSET_X + iconOffsetX + ITEM_CENTERING_INSET,
                        y + ICON_OFFSET_Y + iconOffsetY + ITEM_CENTERING_INSET));
    }

    @Override
    public boolean isCurrentlyUsed(Screen currentScreen) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        return currentEntry(player)
                .map(entry -> BackpackCatalogService.isEntryActive(entry, currentScreen, player))
                .orElse(false);
    }

    @Override
    public Component getTooltip() {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return Component.translatable("tooltip.sophisticatedtab.tab.backpack_empty");
        }
        return currentEntry(player)
                .map(BackpackEntry::displayName)
                .orElseGet(() -> Component.translatable("tooltip.sophisticatedtab.tab.backpack_empty"));
    }
}
