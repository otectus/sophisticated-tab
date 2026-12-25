package dev.otectus.sophisticatedtab.client.backpack;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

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
 * <p>Uses guarded reflection so older Sophisticated Core releases without linked-storage
 * classes still run cleanly, and never creates or mutates item NBT.
 */
public final class LinkedStorageAccess {

    public record EndpointInfo(UUID groupId, UUID endpointId, boolean primary) {}

    private static final AtomicBoolean RESOLVED = new AtomicBoolean(false);
    private static Method getEndpointMethod;
    private static Method isPrimaryEndpointMethod;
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
        if (getEndpointMethod == null || endpointIdMethod == null || groupIdMethod == null) {
            return Optional.empty();
        }
        try {
            Object endpoint = getEndpointMethod.invoke(null, stack);
            if (endpoint == null) {
                return Optional.empty();
            }
            Object groupObj = groupIdMethod.invoke(endpoint);
            Object endpointObj = endpointIdMethod.invoke(endpoint);
            if (!(groupObj instanceof UUID groupId) || !(endpointObj instanceof UUID endpointId)) {
                return Optional.empty();
            }
            boolean primary = false;
            if (isPrimaryEndpointMethod != null) {
                Object p = isPrimaryEndpointMethod.invoke(null, stack);
                primary = Boolean.TRUE.equals(p);
            }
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
                    if (carrier.contains("tag", Tag.TAG_COMPOUND)) {
                        CompoundTag carrierTag = carrier.getCompound("tag");
                        if (carrierTag.contains("inventorySlots", Tag.TAG_INT)) {
                            int saved = carrierTag.getInt("inventorySlots");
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
                Class<?> stackDataCls = Class.forName("net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageStackData");
                Class<?> endpointCls = Class.forName("net.p3pp3rf1y.sophisticatedcore.linkedstorage.LinkedStorageEndpointData");
                getEndpointMethod = stackDataCls.getMethod("getEndpoint", ItemStack.class);
                groupIdMethod = endpointCls.getMethod("groupId");
                endpointIdMethod = endpointCls.getMethod("endpointId");
                try {
                    isPrimaryEndpointMethod = stackDataCls.getMethod("isPrimaryEndpoint", ItemStack.class);
                } catch (Throwable ignored) {
                    isPrimaryEndpointMethod = null;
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
            } catch (Throwable ignored) {
                getEndpointMethod = null;
                isPrimaryEndpointMethod = null;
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
