package dev.otectus.sophisticatedtab.client.backpack;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import dev.otectus.sophisticatedtab.client.catalog.BackpackTarget;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContext;

/**
 * Extracts the exact carried-item route from a {@link BackpackContext} when the
 * open screen represents a top-level carried backpack.
 *
 * <p>Returns empty for nested sub-backpacks ({@link BackpackContext.ItemSubBackpack}),
 * placed backpack blocks ({@link BackpackContext.Block}), and another-player views,
 * so none of those incorrectly highlight a carried backpack tab.
 */
public final class BackpackContextAccess {

    private static final AtomicBoolean RESOLVED = new AtomicBoolean(false);
    private static Field handlerNameField;
    private static Field identifierField;

    private BackpackContextAccess() {}

    public static boolean isTopLevelCarriedItemContext(BackpackContext context) {
        return context instanceof BackpackContext.Item && !(context instanceof BackpackContext.ItemSubBackpack);
    }

    public static Optional<BackpackTarget> itemTarget(BackpackContext context) {
        if (!isTopLevelCarriedItemContext(context)) {
            return Optional.empty();
        }
        BackpackContext.Item itemContext = (BackpackContext.Item) context;
        ensureResolved();
        if (handlerNameField == null || identifierField == null) {
            return Optional.empty();
        }
        try {
            String handlerName = (String) handlerNameField.get(itemContext);
            String identifier = (String) identifierField.get(itemContext);
            int slot = itemContext.getBackpackSlotIndex();
            return Optional.of(new BackpackTarget(handlerName, identifier, slot));
        } catch (Throwable ignored) {
            return Optional.empty();
        }
    }

    private static void ensureResolved() {
        if (RESOLVED.get()) {
            return;
        }
        synchronized (BackpackContextAccess.class) {
            if (RESOLVED.get()) {
                return;
            }
            try {
                Field h = BackpackContext.Item.class.getDeclaredField("handlerName");
                h.setAccessible(true);
                Field id = BackpackContext.Item.class.getDeclaredField("identifier");
                id.setAccessible(true);
                handlerNameField = h;
                identifierField = id;
            } catch (Throwable ignored) {
                handlerNameField = null;
                identifierField = null;
            } finally {
                RESOLVED.set(true);
            }
        }
    }
}
