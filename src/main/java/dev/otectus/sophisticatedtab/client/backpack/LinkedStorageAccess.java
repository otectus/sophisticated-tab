package dev.otectus.sophisticatedtab.client.backpack;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;

/**
 * Read-only access to Sophisticated Core's physical linked-storage endpoint metadata
 * and client-synced shared group capacity.
 *
 * <p>Uses guarded reflection so older Sophisticated Core releases (such as 1.4.89)
 * without linked-storage components still run cleanly, and never mutates item components.
 */
public final class LinkedStorageAccess {

    public record EndpointInfo(UUID groupId, UUID endpointId, boolean primary) {}

    private static final AtomicBoolean RESOLVED = new AtomicBoolean(false);
    private static DataComponentType<?> endpointComponent;
    private static DataComponentType<?> primaryEndpointComponent;
    private static Method groupIdMethod;
    private static Method endpointIdMethod;
    private static Method clientInventorySlotsMethod;
    private static Method clientColumnsTakenMethod;
    private static Method clientHostDescriptorMethod;

    private LinkedStorageAccess() {}

    public static Optional<EndpointInfo> readEndpoint(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        ensureResolved();
        if (endpointComponent == null || endpointIdMethod == null || groupIdMethod == null) {
            return Optional.empty();
        }
        try {
            Object endpoint = stack.get(endpointComponent);
            if (endpoint == null) {
                return Optional.empty();
            }
            Object groupObj = groupIdMethod.invoke(endpoint);
            Object endpointObj = endpointIdMethod.invoke(endpoint);
            if (!(groupObj instanceof UUID groupId) || !(endpointObj instanceof UUID endpointId)) {
                return Optional.empty();
            }
            boolean primary = primaryEndpointComponent != null
                    && Boolean.TRUE.equals(stack.get(primaryEndpointComponent));
            return Optional.of(new EndpointInfo(groupId, endpointId, primary));
        } catch (Throwable ignored) {
            return Optional.empty();
        }
    }

    public static Optional<UUID> readEndpointUuid(ItemStack stack) {
        return readEndpoint(stack).map(EndpointInfo::endpointId);
    }

    public static Optional<Integer> readSyncedInventorySlots(UUID groupId) {
        if (groupId == null) {
            return Optional.empty();
        }
        ensureResolved();
        if (clientInventorySlotsMethod != null) {
            try {
                Object res = clientInventorySlotsMethod.invoke(null, groupId);
                if (res instanceof Optional<?> opt && opt.orElse(null) instanceof Integer slots && slots > 0) {
                    return Optional.of(slots);
                }
            } catch (Throwable ignored) {
            }
        }
        if (clientHostDescriptorMethod != null) {
            try {
                Object res = clientHostDescriptorMethod.invoke(null, groupId);
                if (res instanceof Optional<?> opt && opt.orElse(null) instanceof CompoundTag desc
                        && desc.contains("virtualCarrier", Tag.TAG_COMPOUND)) {
                    CompoundTag carrier = desc.getCompound("virtualCarrier");
                    if (carrier.contains("components", Tag.TAG_COMPOUND)) {
                        CompoundTag comps = carrier.getCompound("components");
                        if (comps.contains("sophisticatedcore:number_of_inventory_slots", Tag.TAG_INT)) {
                            int saved = comps.getInt("sophisticatedcore:number_of_inventory_slots");
                            if (saved > 0) {
                                return Optional.of(saved);
                            }
                        }
                    }
                    ResourceLocation itemId = ResourceLocation.tryParse(carrier.getString("id"));
                    if (itemId != null && BuiltInRegistries.ITEM.containsKey(itemId)) {
                        Item item = BuiltInRegistries.ITEM.get(itemId);
                        if (item instanceof BackpackItem backpackItem) {
                            return Optional.of(backpackItem.getNumberOfSlots());
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return Optional.empty();
    }

    public static Optional<Integer> readSyncedColumnsTaken(UUID groupId) {
        if (groupId == null) {
            return Optional.empty();
        }
        ensureResolved();
        if (clientColumnsTakenMethod == null) {
            return Optional.empty();
        }
        try {
            Object res = clientColumnsTakenMethod.invoke(null, groupId);
            if (res instanceof Optional<?> opt && opt.orElse(null) instanceof Integer cols && cols >= 0) {
                return Optional.of(cols);
            }
        } catch (Throwable ignored) {
        }
        return Optional.empty();
    }

    private static void ensureResolved() {
        if (RESOLVED.get()) {
            return;
        }
        synchronized (LinkedStorageAccess.class) {
            if (RESOLVED.get()) {
                return;
            }
            try {
                Class<?> componentsCls = Class.forName("net.p3pp3rf1y.sophisticatedcore.init.ModCoreDataComponents");
                Field field = componentsCls.getField("LINKED_STORAGE_ENDPOINT");
                Object holder = field.get(null);
                if (holder instanceof Supplier<?> supplier && supplier.get() instanceof DataComponentType<?> type) {
                    Class<?> endpointCls = Class.forName("net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageEndpointData");
                    endpointComponent = type;
                    groupIdMethod = endpointCls.getMethod("groupId");
                    endpointIdMethod = endpointCls.getMethod("endpointId");
                    try {
                        Field primaryField = componentsCls.getField("LINKED_STORAGE_PRIMARY_ENDPOINT");
                        Object primaryHolder = primaryField.get(null);
                        if (primaryHolder instanceof Supplier<?> ps && ps.get() instanceof DataComponentType<?> pt) {
                            primaryEndpointComponent = pt;
                        }
                    } catch (Throwable ignored) {
                        primaryEndpointComponent = null;
                    }
                    try {
                        Class<?> clientCls = Class.forName("net.p3pp3rf1y.sophisticatedcore.linkedstorage.ClientLinkedStorageContents");
                        clientInventorySlotsMethod = clientCls.getMethod("getInventorySlots", UUID.class);
                        clientColumnsTakenMethod = clientCls.getMethod("getColumnsTaken", UUID.class);
                        clientHostDescriptorMethod = clientCls.getMethod("getHostDescriptor", UUID.class);
                    } catch (Throwable ignored) {
                        clientInventorySlotsMethod = null;
                        clientColumnsTakenMethod = null;
                        clientHostDescriptorMethod = null;
                    }
                }
            } catch (Throwable ignored) {
                endpointComponent = null;
                primaryEndpointComponent = null;
                groupIdMethod = null;
                endpointIdMethod = null;
                clientInventorySlotsMethod = null;
                clientColumnsTakenMethod = null;
                clientHostDescriptorMethod = null;
            } finally {
                RESOLVED.set(true);
            }
        }
    }
}
