package com.mrfloris.exportbook;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/** Admission checks on the workflow worker. Only completed writes consume a cooldown. */
final class ExportLimits {
    private final ExportSettings settings;
    private final Clock clock;
    private final Map<UUID, Instant> nextAllowed = new HashMap<>();

    ExportLimits(ExportSettings settings, Clock clock) {
        this.settings = settings;
        this.clock = clock;
    }

    void check(UUID player, int bytes) throws BookExportException {
        if (player != null && settings.cooldownSeconds() > 0) {
            Instant now = clock.instant();
            nextAllowed.values().removeIf(until -> !until.isAfter(now));
            Instant until = nextAllowed.get(player);
            if (until != null) {
                Duration remaining = Duration.between(now, until);
                long seconds = remaining.getSeconds() + (remaining.getNano() == 0 ? 0 : 1);
                throw new BookExportException("Please wait " + seconds + " second(s) before exporting again.");
            }
        }
        checkStorage(settings, bytes);
    }

    static void checkStorage(ExportSettings settings, long bytes) throws BookExportException {
        if (bytes < 0 || (settings.maxExportBytes() > 0 && bytes > settings.maxExportBytes())) {
            throw new BookExportException("The generated file exceeds the export limit of "
                    + settings.maxExportBytes() + " UTF-8 bytes.");
        }
        if (settings.maxFiles() == 0 && settings.maxStorageBytes() == 0) {
            return;
        }

        // Include all four text scopes. Manifests, locks and recovery journals are never quota targets.
        int remainingFiles = settings.maxFiles();
        long remainingBytes = (long) settings.maxStorageBytes() - bytes;
        if (settings.maxStorageBytes() > 0 && remainingBytes < 0) {
            throw storageFull();
        }
        for (FileScope scope : FileScope.values()) {
            Path directory = scope.directory(settings);
            if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
                throw new BookExportException("Unable to verify the workflow storage limit.");
            }
            try (Stream<Path> paths = Files.list(directory)) {
                var iterator = paths.iterator();
                while (iterator.hasNext()) {
                    Path path = iterator.next();
                    if (!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".txt")) {
                        continue;
                    }
                    BasicFileAttributes entry = Files.readAttributes(path, BasicFileAttributes.class,
                            LinkOption.NOFOLLOW_LINKS);
                    if (!entry.isRegularFile()) {
                        continue;
                    }
                    if (settings.maxFiles() > 0 && --remainingFiles <= 0) {
                        throw new BookExportException("The workflow text file limit has been reached. Contact staff.");
                    }
                    if (settings.maxStorageBytes() > 0) {
                        if (entry.size() > remainingBytes) {
                            throw storageFull();
                        }
                        remainingBytes -= entry.size();
                    }
                }
            } catch (IOException | UncheckedIOException exception) {
                throw new BookExportException("Unable to verify the workflow storage limit.", exception);
            }
        }
    }

    void record(UUID player) {
        if (player != null && settings.cooldownSeconds() > 0) {
            nextAllowed.put(player, clock.instant().plusSeconds(settings.cooldownSeconds()));
        }
    }

    private static BookExportException storageFull() {
        return new BookExportException("This export would exceed the workflow storage limit. Contact staff.");
    }
}
