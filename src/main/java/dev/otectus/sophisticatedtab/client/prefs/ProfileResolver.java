package dev.otectus.sophisticatedtab.client.prefs;

import java.nio.file.Path;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Resolves the active {@link ScopeKey} from the running client, and caches it for
 * the lifetime of the connection.
 *
 * <p>Single-player (including "Open to LAN") is keyed by the save's <em>folder</em>
 * name, which is stable across a rename and distinct across recreate-with-the-
 * same-display-name. Multiplayer, LAN-joined and Realms sessions are keyed by the
 * normalised connection address. The player UUID is part of every persistent
 * scope so a second account on one machine gets its own layout.
 *
 * <h2>Why cache</h2>
 *
 * Resolving a single-player scope calls {@code MinecraftServer.getWorldPath},
 * which builds and normalises a {@link Path} and touches the filesystem
 * abstraction. Preference lookups happen on every catalogue projection, so this
 * used to run inside interactive paths for no benefit — the answer cannot change
 * without a login or logout, both of which invalidate the cache explicitly.
 */
public final class ProfileResolver {

    private static ScopeKey cached = ScopeKey.UNKNOWN;
    private static UUID cachedPlayerUuid;

    private ProfileResolver() {}

    /** Drops the cached scope. Call on login, logout and disconnect. */
    public static void invalidate() {
        cached = ScopeKey.UNKNOWN;
        cachedPlayerUuid = null;
    }

    public static ScopeKey activeScope() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return ScopeKey.UNKNOWN;
        }
        LocalPlayer player = mc.player;
        if (player == null) {
            return ScopeKey.UNKNOWN;
        }
        UUID playerUuid = player.getUUID();
        if (cached.isPersistent() && playerUuid.equals(cachedPlayerUuid)) {
            return cached;
        }

        ScopeKey resolved = resolve(mc, playerUuid);
        if (resolved.isPersistent()) {
            cached = resolved;
            cachedPlayerUuid = playerUuid;
        }
        return resolved;
    }

    private static ScopeKey resolve(Minecraft mc, UUID playerUuid) {
        MinecraftServer integrated = mc.getSingleplayerServer();
        if (integrated != null) {
            String folder = levelFolderName(integrated);
            if (folder == null || folder.isEmpty()) {
                // Only when getWorldPath gave us nothing usable. Still scoped by
                // player UUID, so the ambiguity stays contained to one account.
                folder = integrated.getWorldData().getLevelName();
            }
            if (folder == null || folder.isEmpty()) {
                return ScopeKey.UNKNOWN;
            }
            return ScopeKey.singleplayer(folder, playerUuid);
        }

        ServerData server = mc.getCurrentServer();
        if (server != null && server.ip != null && !server.ip.isEmpty()) {
            return ScopeKey.multiplayer(server.ip, playerUuid);
        }

        return ScopeKey.UNKNOWN;
    }

    private static String levelFolderName(MinecraftServer server) {
        try {
            Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            Path name = root.getFileName();
            return name != null ? name.toString() : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
