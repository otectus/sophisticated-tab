package dev.otectus.sophisticatedtab.client.gui;

import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.gui.theme.GuiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Tiny floating popup anchored under a right-clicked tab. Renders the parent
 * inventory/backpack screen in an earlier stratum, then dims and presents a
 * vertical list of {@link Entry} actions; clicking outside dismisses it.
 */
public abstract class AbstractTabContextMenu extends Screen {

    protected static final int ENTRY_HEIGHT = 14;
    protected static final int ENTRY_PADDING_X = 6;
    protected static final int MENU_PADDING = 5;
    protected static final int MIN_MENU_WIDTH = 96;

    protected final Screen parent;
    private final int anchorX;
    private final int anchorY;

    private int menuX;
    private int menuY;
    private int menuWidth;
    private int menuHeight;

    protected AbstractTabContextMenu(Component title, Screen parent, int anchorX, int anchorY) {
        super(title);
        this.parent = parent;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
    }

    protected abstract Entry[] entries();

    @Override
    protected void init() {
        Entry[] entries = entries();

        int contentWidth = MIN_MENU_WIDTH;
        for (Entry e : entries) {
            int w = font.width(e.label()) + ENTRY_PADDING_X * 2;
            if (w > contentWidth) contentWidth = w;
        }
        menuWidth = contentWidth + MENU_PADDING * 2;
        menuHeight = entries.length * ENTRY_HEIGHT + MENU_PADDING * 2;

        menuX = clampX(anchorX);
        menuY = clampY(anchorY);

        int y = menuY + MENU_PADDING;
        for (Entry e : entries) {
            Button b = Button.builder(e.label(), btn -> e.action().run())
                    .pos(menuX + MENU_PADDING, y)
                    .size(contentWidth, ENTRY_HEIGHT)
                    .build();
            b.active = e.enabled();
            addRenderableWidget(b);
            y += ENTRY_HEIGHT;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Parent and dim layer are extracted in extractRenderState.
    }

    @Override
    public void onClose() {
        back();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (parent != null) {
            parent.extractBackground(graphics, -1, -1, partialTick);
            parent.extractRenderState(graphics, -1, -1, partialTick);
        }
        graphics.nextStratum();
        graphics.fillGradient(0, 0, this.width, this.height, 0x40000000, 0x60000000);
        GuiTheme.get().draw(graphics, "context_panel", menuX, menuY, menuWidth, menuHeight);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        if (mouseX >= menuX && mouseX < menuX + menuWidth
                && mouseY >= menuY && mouseY < menuY + menuHeight) {
            return super.mouseClicked(event, doubleClick);
        }
        back();
        return true;
    }

    protected void back() {
        BackpackCatalogService.invalidate();
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private int clampX(int desiredX) {
        if (desiredX + menuWidth > this.width) {
            return Math.max(0, this.width - menuWidth);
        }
        return Math.max(0, desiredX);
    }

    private int clampY(int desiredY) {
        if (desiredY + menuHeight > this.height) {
            return Math.max(0, this.height - menuHeight);
        }
        return Math.max(0, desiredY);
    }

    protected record Entry(Component label, boolean enabled, Runnable action) {}
}
