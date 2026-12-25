package dev.otectus.sophisticatedtab.client.backpack;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.entity.player.Player;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider;
import net.p3pp3rf1y.sophisticatedbackpacks.util.PlayerInventoryProvider.BackpackInventorySlotConsumer;

/** Bridges void and boolean {@code PlayerInventoryProvider.runOnBackpacks} descriptors. */
public final class BackpackInventoryAccess {
    private static final MethodHandle WALK = resolveWalk();

    private BackpackInventoryAccess() {}

    private static MethodHandle resolveWalk() {
        try {
            var method = PlayerInventoryProvider.class.getMethod(
                    "runOnBackpacks", Player.class, BackpackInventorySlotConsumer.class);
            if (method.getReturnType() != void.class && method.getReturnType() != boolean.class) {
                throw new IllegalStateException(
                        "Unsupported backpack inventory-provider return type: " + method.getReturnType());
            }
            return MethodHandles.publicLookup().unreflect(method).asType(MethodType.methodType(
                    void.class, PlayerInventoryProvider.class, Player.class, BackpackInventorySlotConsumer.class));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not resolve Sophisticated Backpacks inventory-provider API", e);
        }
    }

    public static void runOnBackpacks(Player player, BackpackInventorySlotConsumer consumer) {
        if (player == null || consumer == null) {
            return;
        }
        try {
            WALK.invokeExact(PlayerInventoryProvider.get(), player, consumer);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException("Backpack inventory traversal failed", e);
        }
    }
}
