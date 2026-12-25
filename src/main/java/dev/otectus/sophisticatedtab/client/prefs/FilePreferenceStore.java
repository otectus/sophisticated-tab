package dev.otectus.sophisticatedtab.client.prefs;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * {@link PreferenceStore} backed by a real file, written through a sibling
 * temporary file and an atomic replace.
 *
 * <p>The temporary file is per-process-unique. A single fixed {@code .tmp} name
 * meant that two Minecraft instances sharing one config directory — a normal
 * setup for people testing a pack — could interleave writes and produce a file
 * containing half of each instance's state.
 */
public final class FilePreferenceStore implements PreferenceStore {

    private static final String TMP_SUFFIX = ".tmp";
    private static final String BROKEN_SUFFIX = ".broken.";
    private static final String BACKUP_SUFFIX = ".bak.";
    /** Abandoned temporary files older than this are cleaned up on the next write. */
    private static final long STALE_TMP_AGE_MILLIS = 60L * 60L * 1000L;

    private final Path file;
    private final Supplier<Instant> clock;
    private final String tmpDiscriminator;

    public FilePreferenceStore(Path file) {
        this(file, Instant::now);
    }

    public FilePreferenceStore(Path file, Supplier<Instant> clock) {
        this.file = file;
        this.clock = clock;
        this.tmpDiscriminator = Long.toHexString(ProcessHandle.current().pid());
    }

    @Override
    public Optional<String> read() throws IOException {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
    }

    @Override
    public void write(String content) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
            cleanStaleTempFiles(parent);
        }
        Path tmp = file.resolveSibling(file.getFileName() + TMP_SUFFIX + "." + tmpDiscriminator);
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            // Some Windows volumes and most network shares reject ATOMIC_MOVE.
            // A plain replace is still far better than writing in place.
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            // Do not leave the partial file behind to be mistaken for state.
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException suppressed) {
                e.addSuppressed(suppressed);
            }
            throw e;
        }
    }

    @Override
    public Optional<String> quarantine() throws IOException {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        Path broken = file.resolveSibling(file.getFileName() + BROKEN_SUFFIX + timestamp());
        Files.move(file, broken, StandardCopyOption.REPLACE_EXISTING);
        return Optional.of(broken.getFileName().toString());
    }

    @Override
    public void backup(String tag) throws IOException {
        if (!Files.isRegularFile(file)) {
            return;
        }
        String safeTag = tag == null || tag.isBlank() ? "backup" : tag.replaceAll("[^A-Za-z0-9._-]", "_");
        Path backup = file.resolveSibling(file.getFileName() + BACKUP_SUFFIX + safeTag);
        if (Files.exists(backup)) {
            // A backup for this reason already exists; the original pre-change
            // state is what matters, so never overwrite it with a later one.
            return;
        }
        Files.copy(file, backup);
    }

    @Override
    public String describe() {
        return file.toString();
    }

    private String timestamp() {
        return clock.get().toString().replace(':', '-');
    }

    /**
     * Removes leftover {@code .tmp.<pid>} files from crashed sessions. Failure
     * here is never fatal: it must not prevent the save that is about to happen.
     */
    private void cleanStaleTempFiles(Path parent) {
        String prefix = file.getFileName() + TMP_SUFFIX;
        long cutoff = clock.get().toEpochMilli() - STALE_TMP_AGE_MILLIS;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(parent, prefix + "*")) {
            for (Path candidate : stream) {
                try {
                    if (Files.getLastModifiedTime(candidate).toMillis() < cutoff) {
                        Files.deleteIfExists(candidate);
                    }
                } catch (IOException ignored) {
                    // Another process may own it; leaving it is harmless.
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // Directory listing is best-effort housekeeping only.
        }
    }
}
