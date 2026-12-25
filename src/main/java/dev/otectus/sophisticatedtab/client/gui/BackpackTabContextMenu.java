package dev.otectus.sophisticatedtab.client.gui;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import dev.otectus.sophisticatedtab.client.backpack.BackpackOpenCoordinator;
import dev.otectus.sophisticatedtab.client.catalog.BackpackCatalogService;
import dev.otectus.sophisticatedtab.client.catalog.BackpackEntry;
import dev.otectus.sophisticatedtab.client.prefs.BackpackTabPreferences;
import dev.otectus.sophisticatedtab.client.prefs.PreferenceProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

// Context menu anchored under a right-clicked backpack tab. Presents four
// actions: Open, Move Left, Move Right, Hide. Move/Hide are greyed out for
// unidentified or ambiguous backpacks.
public final class BackpackTabContextMenu extends AbstractTabContextMenu {

    private final BackpackEntry target;

    public BackpackTabContextMenu(Screen parent, BackpackEntry target, int anchorX, int anchorY) {
        super(Component.translatable("gui.sophisticatedtab.context.title"), parent, anchorX, anchorY);
        this.target = target;
    }

    @Override
    protected Entry[] entries() {
        Optional<UUID> id = target.uuid();
        List<UUID> identifiedVisible = identifiedVisible();
        boolean hasUuid = id.isPresent();
        boolean canMoveLeft = hasUuid
                && PreferenceProfile.canMoveWithinVisible(id.get(), -1, identifiedVisible);
        boolean canMoveRight = hasUuid
                && PreferenceProfile.canMoveWithinVisible(id.get(), +1, identifiedVisible);

        return new Entry[] {
                new Entry(Component.translatable("gui.sophisticatedtab.context.open"), true, this::openBackpack),
                new Entry(Component.translatable("gui.sophisticatedtab.context.moveLeft"), canMoveLeft,
                        () -> id.ifPresent(u -> {
                            BackpackTabPreferences.moveWithinVisible(u, -1, identifiedVisible);
                            back();
                        })),
                new Entry(Component.translatable("gui.sophisticatedtab.context.moveRight"), canMoveRight,
                        () -> id.ifPresent(u -> {
                            BackpackTabPreferences.moveWithinVisible(u, +1, identifiedVisible);
                            back();
                        })),
                new Entry(Component.translatable("gui.sophisticatedtab.context.hide"), hasUuid,
                        () -> id.ifPresent(u -> {
                            BackpackTabPreferences.hide(u);
                            back();
                        })),
        };
    }

    private static List<UUID> identifiedVisible() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? List.of() : BackpackCatalogService.identifiedVisible(mc.player);
    }

    private void openBackpack() {
        if (!BackpackOpenCoordinator.openBackpack(target)) {
            back();
        }
    }
}
