package dev.otectus.sophisticatedtab.client.prefs;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Wires the preference codec, store and save scheduler together and owns their
 * client lifecycle.
 *
 * <p>This class is the only place that knows where the file lives, so the codec
 * and the scheduler stay testable against an in-memory {@link PreferenceStore}.
 */
public final class PreferencesStorage {

    private static final Logger LOG = LoggerFactory.getLogger("sophisticatedtab/prefs");

    private static final String DIR_NAME = "sophisticatedtab";
    private static final String FILE_NAME = "tab_preferences.json";
    /** How long shutdown may wait for a background write before giving up. */
    private static final long SHUTDOWN_FLUSH_TIMEOUT_MS = 2_000L;

    private static final PreferenceDiagnostics DIAGNOSTICS = new PreferenceDiagnostics() {
        @Override public void info(String message) {
            LOG.info(message);
        }

        @Override public void warn(String message, Throwable cause) {
            if (cause == null) {
                LOG.warn(message);
            } else {
                LOG.warn(message, cause);
            }
        }

        @Override public void error(String message, Throwable cause) {
            if (cause == null) {
                LOG.error(message);
            } else {
                LOG.error(message, cause);
            }
        }
    };

    private static final Object LIFECYCLE_LOCK = new Object();
    private static volatile ExecutorService ioExecutor;
    private static volatile PreferenceSaveScheduler scheduler;
    private static volatile PreferenceStore store;

    private PreferencesStorage() {}

    static Path defaultFile() {
        return FMLPaths.CONFIGDIR.get().resolve(DIR_NAME).resolve(FILE_NAME);
    }

    /** Loads preferences and starts the save scheduler. Idempotent. */
    public static void bootstrap() {
        synchronized (LIFECYCLE_LOCK) {
            if (scheduler != null) {
                return;
            }
            ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "sophisticatedtab-prefs-io");
                t.setDaemon(true);
                return t;
            });
            ioExecutor = executor;
            install(new FilePreferenceStore(defaultFile()), executor);
        }
    }

    /** Test/alternate-store entry point. */
    public static void install(PreferenceStore backingStore, Executor executor) {
        synchronized (LIFECYCLE_LOCK) {
            store = backingStore;
            PreferenceRepository repository = BackpackTabPreferences.repository();
            PreferenceRepository.ReadOnlyNotice.setReporter(() -> LOG.warn(
                    "{} was written by a newer version of Sophisticated Tab. Tab preferences are"
                            + " read-only this session so the file is not downgraded; update the mod"
                            + " or move the file aside to make changes.", backingStore.describe()));

            loadInto(repository, backingStore);
            PreferenceSaveScheduler next = new PreferenceSaveScheduler(repository, backingStore, executor, DIAGNOSTICS);
            next.markLoaded();
            scheduler = next;
        }
    }

    private static void loadInto(PreferenceRepository repository, PreferenceStore backingStore) {
        Optional<String> document;
        try {
            document = backingStore.read();
        } catch (IOException | RuntimeException e) {
            LOG.warn("Could not read {}; starting from defaults for this session.", backingStore.describe(), e);
            repository.load(PreferenceState.EMPTY, false);
            return;
        }

        if (document.isEmpty()) {
            LOG.info("No {} present; using defaults.", backingStore.describe());
            repository.load(PreferenceState.EMPTY, false);
            return;
        }

        PreferencesCodec.ParseOutcome outcome = PreferencesCodec.parse(document.get());
        logDiagnostics(outcome.diagnostics());

        if (outcome.isCorrupt()) {
            quarantine(backingStore);
            repository.load(PreferenceState.EMPTY, false);
            return;
        }

        PreferenceState state = outcome.state();
        // A normalised or migratable file should be rewritten so the corrections
        // become durable; a read-only (future-schema) file must never be.
        boolean needsRewrite = switch (outcome.status()) {
            case NORMALIZED, MIGRATABLE -> true;
            case OK, FUTURE_SCHEMA, CORRUPT -> false;
        };
        repository.load(state, needsRewrite);

        int legacyCount = state.legacyProfiles().size();
        LOG.info("Loaded {} profile(s) from {}{}.",
                state.profiles().size(),
                backingStore.describe(),
                legacyCount == 0 ? "" : " (" + legacyCount + " older-schema profile(s) preserved for migration)");
    }

    private static void logDiagnostics(List<String> diagnostics) {
        for (String message : diagnostics) {
            LOG.warn("tab_preferences.json: {}", message);
        }
    }

    private static void quarantine(PreferenceStore backingStore) {
        try {
            Optional<String> moved = backingStore.quarantine();
            moved.ifPresentOrElse(
                    name -> LOG.warn("Preserved unreadable preferences as {} and started fresh.", name),
                    () -> LOG.warn("Unreadable preferences had already been removed; starting fresh."));
        } catch (IOException | RuntimeException e) {
            LOG.error("Could not move unreadable preferences aside; they will be overwritten on the next save.", e);
        }
    }

    /** Called once per client tick. */
    public static void tick() {
        PreferenceSaveScheduler current = scheduler;
        if (current != null) {
            current.tick();
        }
    }

    /** Bounded synchronous flush for logout and client shutdown. */
    public static void flushNow() {
        PreferenceSaveScheduler current = scheduler;
        if (current != null) {
            current.flushBlocking(SHUTDOWN_FLUSH_TIMEOUT_MS);
        }
    }

    /** Flushes and stops the background writer. Called when the client stops. */
    public static void shutdown() {
        PreferenceSaveScheduler current;
        ExecutorService executor;
        synchronized (LIFECYCLE_LOCK) {
            current = scheduler;
            executor = ioExecutor;
            scheduler = null;
            ioExecutor = null;
        }
        if (current != null) {
            current.flushBlocking(SHUTDOWN_FLUSH_TIMEOUT_MS);
        }
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(SHUTDOWN_FLUSH_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    public static boolean hasPendingChanges() {
        PreferenceSaveScheduler current = scheduler;
        return current != null && current.hasPendingChanges();
    }
}
