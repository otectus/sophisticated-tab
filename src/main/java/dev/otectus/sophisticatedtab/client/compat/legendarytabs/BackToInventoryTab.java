package dev.otectus.sophisticatedtab.client.compat.legendarytabs;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import sfiomn.legendarytabs.api.tabs_menu.TabBase;
import sfiomn.legendarytabs.api.tabs_menu.TabsMenu;

public final class BackToInventoryTab extends TabBase {

    private static final ResourceLocation ICON =
            ResourceLocation.fromNamespaceAndPath("legendarytabs", "textures/gui/inventory.png");

    private static final int TAB_PRIORITY = 10;

    @Override
    public String getId() {
        return "sophisticatedtab_back_to_inventory";
    }

    @Override
    public ResourceLocation getIconTexture() {
        return ICON;
    }

    @Override
    public void openTargetScreen(Player player) {
        BackpackOpenCoordinator.openInventoryFromBackpack(player);
    }

    @Override
    public boolean isEnabled(Player player) {
        return true;
    }

    @Override
    public void initTabOnScreens() {
        TabsMenu.addTabToScreen(this, BackpackScreen.class,
                SophisticatedBackpacksSizing::getWidth,
                SophisticatedBackpacksSizing::getHeight,
                TAB_PRIORITY);
    }

    @Override
    public boolean isCurrentlyUsed(Screen currentScreen) {
        return false;
    }

    @Override
    public Component getTooltip() {
        return Component.translatable("tooltip.sophisticatedtab.tab.inventory");
    }
}
