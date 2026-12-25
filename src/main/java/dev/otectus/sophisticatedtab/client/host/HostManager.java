package dev.otectus.sophisticatedtab.client.host;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Holds the active tab-host bridge and one-time missing-host notification state. */
public final class HostManager {

    private static volatile HostKind activeHost = HostKind.NONE;
    private static volatile TabHostBridge activeBridge;
    private static boolean missingHostNoticePending;
    private static boolean missingHostNoticeShown;

    private HostManager() {}

    public static void setActiveHost(HostKind kind, TabHostBridge bridge) {
        activeHost = kind == null ? HostKind.NONE : kind;
        activeBridge = bridge;
    }

    public static HostKind activeHost() {
        return activeHost;
    }

    public static void requestRefresh() {
        TabHostBridge bridge = activeBridge;
        if (bridge != null) {
            bridge.requestRefresh();
        }
    }

    public static boolean isHostEditing(Screen screen) {
        TabHostBridge bridge = activeBridge;
        return screen != null && bridge != null && bridge.isEditing(screen);
    }

    public static void onReturnToInventory() {
        TabHostBridge bridge = activeBridge;
        if (bridge != null) {
            bridge.onReturnToInventory();
        }
    }

    public static void markMissingHostNoticePending() {
        missingHostNoticePending = true;
    }

    public static void notifyMissingHostIfPending() {
        if (!missingHostNoticePending || missingHostNoticeShown) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        missingHostNoticeShown = true;
        missingHostNoticePending = false;
        mc.player.displayClientMessage(Component.translatable("message.sophisticatedtab.missing_host"), false);
    }
}
