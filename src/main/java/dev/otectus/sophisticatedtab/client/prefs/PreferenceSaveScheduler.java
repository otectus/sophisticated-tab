package dev.otectus.sophisticatedtab.client.prefs;

import java.util.concurrent.Executor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Decides <em>when</em> preference state reaches disk, and what happens when it
 * cannot.
 *
 * <h2>Coalescing</h2>
 *
 * Dragging a tab produces one mutation; dragging four tabs in three seconds
 * produces four. Writing on the very next tick after each one meant four full
 * serialise-and-replace cycles on the client thread during an interaction the
 * user experiences as a single gesture. A short debounce collapses a burst into
 * one write, and any change that arrives while the timer is running restarts it.
 *
 * <h2>Failure</h2>
 *
 * A write failure never discards pending state. The scheduler tracks the highest
 * revision it has actually persisted; anything newer stays pending indefinitely,
 * across any number of failed attempts. Retries back off exponentially instead of
 * hammering a read-only config directory once per tick, and the sustained-failure
 * condition is reported exactly once rather than every attempt.
 *
 * <h2>Threading</h2>
 *
 * Serialisation happens on the caller's thread from an immutable snapshot; only
 * the filesystem replacement is handed to {@code ioExecutor}. That means the
 * background writer never touches live model state, so there is no lock and no
 * possibility of writing a half-applied mutation. All scheduler bookkeeping is
 * touched only from {@link #tick()} / {@link #flushBlocking(long)}, which run on
 * the client thread; the worker communicates back through a single atomic
 * reference that the client thread drains.
 */
public final class PreferenceSaveScheduler {

    /** Ticks of quiet required before a burst of mutations is written. */
    static final int DEBOUNCE_TICKS = 20;
    /** First retry delay after a failed write. */
    static final int BASE_BACKOFF_TICKS = 40;
    /** Ceiling on the exponential retry delay (5 minutes at 20 tps). */
    static final int MAX_BACKOFF_TICKS = 6_000;
    /** Consecutive failures after which sustained failure is reported once. */
    static final int SUSTAINED_FAILURE_THRESHOLD = 5;

    private final PreferenceRepository repository;
    private final PreferenceStore store;
    private final Executor ioExecutor;
    private final PreferenceDiagnostics diagnostics;

    /** Exactly one write may be in flight; also used to bound a synchronous flush. */
    private final Semaphore ioSlot = new Semaphore(1);
    private final AtomicReference<Outcome> completed = new AtomicReference<>();
    private final Object stateLock = new Object();

    private volatile long persistedRevision;
    private long lastSeenRevision;
    private int quietTicks;
    private int backoffTicks;
    private int consecutiveFailures;
    private boolean sustainedFailureReported;

    public PreferenceSaveScheduler(PreferenceRepository repository,
                                   PreferenceStore store,
                                   Executor ioExecutor,
                                   PreferenceDiagnostics diagnostics) {
        this.repository = repository;
        this.store = store;
        this.ioExecutor = ioExecutor;
        this.diagnostics = diagnostics == null ? PreferenceDiagnostics.NOOP : diagnostics;
        this.persistedRevision = repository.loadedRevision();
        this.lastSeenRevision = repository.revision();
    }

    /** Marks everything up to the repository's current revision as already durable. */
    public void markLoaded() {
        synchronized (stateLock) {
            this.persistedRevision = repository.loadedRevision();
            this.lastSeenRevision = repository.revision();
            this.quietTicks = 0;
            this.backoffTicks = 0;
            this.consecutiveFailures = 0;
            this.sustainedFailureReported = false;
        }
    }

    public boolean hasPendingChanges() {
        return repository.revision() > persistedRevision;
    }

    /** Highest revision confirmed on disk. Exposed for tests and diagnostics. */
    public long persistedRevision() {
        return persistedRevision;
    }

    /** Called once per client tick. */
    public void tick() {
        boolean shouldSubmit;
        synchronized (stateLock) {
            drainOutcomeLocked();

            long revision = repository.revision();
            if (revision != lastSeenRevision) {
                lastSeenRevision = revision;
                quietTicks = 0;
            } else {
                quietTicks++;
            }

            if (repository.isReadOnly() || revision <= persistedRevision) {
                return;
            }
            if (backoffTicks > 0) {
                backoffTicks--;
                return;
            }
            if (quietTicks < DEBOUNCE_TICKS) {
                return;
            }
            shouldSubmit = ioSlot.tryAcquire();
        }
        if (shouldSubmit) {
            submitAsyncWithSlot();
        }
    }

    /**
     * Writes any pending state before the caller proceeds, waiting at most
     * {@code timeoutMillis} for an in-flight background write.
     *
     * <p>Safe to invoke from a JVM shutdown hook concurrently with {@link #tick()}.
     *
     * @return true when nothing remains pending afterwards
     */
    public boolean flushBlocking(long timeoutMillis) {
        synchronized (stateLock) {
            drainOutcomeLocked();
            if (repository.isReadOnly()) {
                return true;
            }
        }

        boolean acquired;
        try {
            acquired = ioSlot.tryAcquire(Math.max(0L, timeoutMillis), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            acquired = false;
        }
        if (!acquired) {
            diagnostics.warn("Timed out waiting for a background preference write; "
                    + "pending changes remain and will be retried.", null);
            return false;
        }
        try {
            long revision;
            synchronized (stateLock) {
                drainOutcomeLocked();
                revision = repository.revision();
                if (revision <= persistedRevision) {
                    return true;
                }
            }
            Outcome outcome = writeNow(revision);
            synchronized (stateLock) {
                applyOutcomeLocked(outcome);
            }
            return outcome.success();
        } finally {
            ioSlot.release();
        }
    }

    // ----- internals ----------------------------------------------------------

    private void submitAsyncWithSlot() {
        final long revision = repository.revision();
        final String document;
        try {
            document = PreferencesCodec.serialize(repository.snapshot());
        } catch (RuntimeException e) {
            ioSlot.release();
            synchronized (stateLock) {
                applyOutcomeLocked(Outcome.failure(revision, e));
            }
            return;
        }
        final boolean backupBeforeWrite = repository.consumeMigrationBackupRequest();
        try {
            ioExecutor.execute(() -> {
                Outcome outcome;
                try {
                    if (backupBeforeWrite) {
                        performMigrationBackup();
                    }
                    store.write(document);
                    outcome = Outcome.success(revision);
                } catch (Exception | LinkageError e) {
                    outcome = Outcome.failure(revision, e);
                }
                // Publish before releasing the slot, so a flush that acquires it
                // the instant we let go still observes this result.
                completed.set(outcome);
                ioSlot.release();
            });
        } catch (RuntimeException e) {
            // The executor rejected the task (client is shutting down). Write on
            // this thread instead of dropping the change; we still hold the slot,
            // so nothing else can be writing concurrently.
            Outcome outcome;
            try {
                if (backupBeforeWrite) {
                    performMigrationBackup();
                }
                store.write(document);
                outcome = Outcome.success(revision);
            } catch (Exception | LinkageError writeErr) {
                outcome = Outcome.failure(revision, writeErr);
            } finally {
                ioSlot.release();
            }
            synchronized (stateLock) {
                applyOutcomeLocked(outcome);
            }
        }
    }

    private Outcome writeNow(long revision) {
        try {
            String document = PreferencesCodec.serialize(repository.snapshot());
            if (repository.consumeMigrationBackupRequest()) {
                performMigrationBackup();
            }
            store.write(document);
            return Outcome.success(revision);
        } catch (Exception | LinkageError e) {
            return Outcome.failure(revision, e);
        }
    }

    private void performMigrationBackup() {
        try {
            store.backup("pre-v" + PreferenceState.SCHEMA_VERSION);
        } catch (Exception e) {
            // A missing backup must not block the save itself; the original
            // data is still present in the state we are about to write.
            diagnostics.warn("Could not back up the previous preference file before migrating.", e);
        }
    }

    private void drainOutcomeLocked() {
        Outcome outcome = completed.getAndSet(null);
        if (outcome != null) {
            applyOutcomeLocked(outcome);
        }
    }

    private void applyOutcomeLocked(Outcome outcome) {
        if (outcome.success()) {
            if (outcome.revision() > persistedRevision) {
                persistedRevision = outcome.revision();
            }
            if (consecutiveFailures > 0) {
                diagnostics.info("Preference file write recovered after " + consecutiveFailures + " failure(s).");
            }
            consecutiveFailures = 0;
            backoffTicks = 0;
            sustainedFailureReported = false;
            return;
        }

        consecutiveFailures++;
        backoffTicks = backoffFor(consecutiveFailures);
        if (consecutiveFailures == 1) {
            diagnostics.warn("Could not write preferences to " + store.describe()
                    + "; keeping changes in memory and retrying.", outcome.cause());
        } else if (consecutiveFailures == SUSTAINED_FAILURE_THRESHOLD && !sustainedFailureReported) {
            sustainedFailureReported = true;
            diagnostics.error("Preferences have failed to save " + consecutiveFailures
                    + " times in a row (" + store.describe()
                    + "). Tab layout changes are kept in memory for this session and retried"
                    + " with a growing delay; check the file's permissions and free disk space.",
                    outcome.cause());
        }
    }

    static int backoffFor(int consecutiveFailures) {
        if (consecutiveFailures <= 0) {
            return 0;
        }
        long ticks = (long) BASE_BACKOFF_TICKS << Math.min(consecutiveFailures - 1, 16);
        return (int) Math.min(ticks, MAX_BACKOFF_TICKS);
    }

    private record Outcome(boolean success, long revision, Throwable cause) {
        static Outcome success(long revision) {
            return new Outcome(true, revision, null);
        }

        static Outcome failure(long revision, Throwable cause) {
            return new Outcome(false, revision, cause);
        }
    }
}
