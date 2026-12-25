package dev.otectus.sophisticatedtab.client.prefs;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PersistenceParityTest {
    @TempDir Path directory;

    @Test void atomicWriteBackupAndQuarantinePreserveRecoverableData() throws Exception {
        Path file = directory.resolve("config/tab_preferences.json");
        FilePreferenceStore store = new FilePreferenceStore(file);
        assertTrue(store.read().isEmpty());
        store.write("original");
        store.backup("migration-v3");
        store.write("updated");
        store.backup("migration-v3");
        assertEquals("original", Files.readString(file.resolveSibling("tab_preferences.json.bak.migration-v3")));
        assertEquals("updated", store.read().orElseThrow());
        String quarantined = store.quarantine().orElseThrow();
        assertTrue(store.read().isEmpty());
        assertEquals("updated", Files.readString(file.resolveSibling(quarantined)));
    }

    @Test void saveFailuresRetainPendingRevisionAndRecoverOnRetry() {
        PreferenceRepository repo = new PreferenceRepository();
        MemoryStore store = new MemoryStore();
        var scheduler = new PreferenceSaveScheduler(repo, store, Runnable::run, PreferenceDiagnostics.NOOP);
        repo.setSettingsTabHidden(true);
        store.fail = true;
        assertFalse(scheduler.flushBlocking(100));
        assertTrue(scheduler.hasPendingChanges());
        store.fail = false;
        assertTrue(scheduler.flushBlocking(100));
        assertFalse(scheduler.hasPendingChanges());
        assertTrue(PreferencesCodec.parse(store.text).state().settingsTabHidden());
    }

    @Test void debounceCoalescesMutationsAndLogoutFlushSavesLatestSnapshot() {
        PreferenceRepository repo = new PreferenceRepository();
        MemoryStore store = new MemoryStore();
        var scheduler = new PreferenceSaveScheduler(repo, store, Runnable::run, PreferenceDiagnostics.NOOP);
        repo.setSettingsTabHidden(true);
        scheduler.tick();
        repo.hide(ScopeKey.singleplayer("world", new UUID(0, 1)), new UUID(0, 2));
        scheduler.tick();
        assertEquals(0, store.writes);
        assertTrue(scheduler.flushBlocking(100));
        assertEquals(1, store.writes);
        var saved = PreferencesCodec.parse(store.text).state();
        assertTrue(saved.settingsTabHidden());
        assertEquals(1, saved.profiles().size());
    }

    @Test void olderAsyncWriteCannotOverwriteNewerFlushedRevision() throws Exception {
        PreferenceRepository repo = new PreferenceRepository();
        MemoryStore store = new MemoryStore();
        var asyncStarted = new java.util.concurrent.CountDownLatch(1);
        var releaseAsync = new java.util.concurrent.CountDownLatch(1);
        var scheduler = new PreferenceSaveScheduler(repo, store, r -> {
            Thread t = new Thread(() -> {
                asyncStarted.countDown();
                try {
                    releaseAsync.await();
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                r.run();
            });
            t.setDaemon(true);
            t.start();
        }, PreferenceDiagnostics.NOOP);

        ScopeKey scope = ScopeKey.singleplayer("world", new UUID(0, 1));
        repo.hide(scope, new UUID(0, 10));
        for (int i = 0; i <= PreferenceSaveScheduler.DEBOUNCE_TICKS; i++) {
            scheduler.tick();
        }
        assertTrue(asyncStarted.await(2, java.util.concurrent.TimeUnit.SECONDS));

        // Mutate again while the earlier async write is still in flight.
        repo.hide(scope, new UUID(0, 20));
        releaseAsync.countDown();
        assertTrue(scheduler.flushBlocking(2000));

        var saved = PreferencesCodec.parse(store.text).state();
        assertTrue(saved.profile(scope.toStorageKey()).isHidden(new UUID(0, 10)));
        assertTrue(saved.profile(scope.toStorageKey()).isHidden(new UUID(0, 20)));
    }

    @Test void migrationBackupRunsOnBackgroundExecutorNotCallerThread() throws Exception {
        PreferenceRepository repo = new PreferenceRepository();
        var v2 = PreferencesCodec.parse("""
                {
                  "version": 2,
                  "profiles": {
                    "sp:world": {
                      "orderedBackpacks": ["00000000-0000-0000-0000-000000000001"],
                      "hiddenBackpacks": []
                    }
                  }
                }
                """);
        repo.load(v2.state(), true);

        MemoryStore store = new MemoryStore();
        var done = new java.util.concurrent.CountDownLatch(1);
        var backupThread = new java.util.concurrent.atomic.AtomicReference<String>();
        var callerThread = Thread.currentThread().getName();
        PreferenceStore trackingStore = new PreferenceStore() {
            @Override public Optional<String> read() { return store.read(); }
            @Override public void write(String content) throws IOException {
                store.write(content);
                done.countDown();
            }
            @Override public Optional<String> quarantine() { return Optional.empty(); }
            @Override public void backup(String tag) {
                backupThread.set(Thread.currentThread().getName());
            }
            @Override public String describe() { return "tracking"; }
        };

        var scheduler = new PreferenceSaveScheduler(repo, trackingStore, r -> {
            Thread t = new Thread(r, "test-prefs-io-worker");
            t.setDaemon(true);
            t.start();
        }, PreferenceDiagnostics.NOOP);

        for (int i = 0; i <= PreferenceSaveScheduler.DEBOUNCE_TICKS; i++) {
            scheduler.tick();
        }
        assertTrue(done.await(2, java.util.concurrent.TimeUnit.SECONDS));
        assertEquals("test-prefs-io-worker", backupThread.get());
        assertNotEquals(callerThread, backupThread.get());
    }

    @Test void concurrentTickAndFlushBlockingCompleteCleanly() throws Exception {
        PreferenceRepository repo = new PreferenceRepository();
        MemoryStore store = new MemoryStore();
        var executor = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "test-concurrent-io");
            t.setDaemon(true);
            return t;
        });
        try {
            var scheduler = new PreferenceSaveScheduler(repo, store, executor, PreferenceDiagnostics.NOOP);
            ScopeKey scope = ScopeKey.singleplayer("world", new UUID(0, 7));
            var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
            Thread shutdownThread = new Thread(() -> {
                try {
                    for (int i = 0; i < 40; i++) {
                        scheduler.flushBlocking(500);
                    }
                } catch (Throwable t) {
                    failure.compareAndSet(null, t);
                }
            });
            shutdownThread.start();
            for (int i = 1; i <= 40; i++) {
                repo.hide(scope, new UUID(0, i));
                for (int t = 0; t <= PreferenceSaveScheduler.DEBOUNCE_TICKS; t++) {
                    scheduler.tick();
                }
            }
            shutdownThread.join(5000);
            assertNull(failure.get());
            assertTrue(scheduler.flushBlocking(2000));
            var saved = PreferencesCodec.parse(store.text).state().profile(scope.toStorageKey());
            assertTrue(saved.isHidden(new UUID(0, 40)));
        } finally {
            executor.shutdownNow();
        }
    }

    private static class MemoryStore implements PreferenceStore {
        String text;
        boolean fail;
        int writes;
        public Optional<String> read() { return Optional.ofNullable(text); }
        public void write(String content) throws IOException {
            if (fail) throw new IOException("simulated disk failure");
            text = content;
            writes++;
        }
        public Optional<String> quarantine() { return Optional.empty(); }
        public void backup(String tag) {}
        public String describe() { return "memory"; }
    }
}
