package com.mrfloris.exportbook;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Worker-owned, one selection per reviewer. Remove a verified group from active
 * storage only after durable, byte-identical copies exist in a new private folder.
 */
final class Retention {
    private static final int MAX_FILE = 8 * 1024 * 1024;
    private static final String PREFIX = ".bookexport-retained-";
    private final AtomicMetadataFileStore store = new AtomicMetadataFileStore();
    private final Map<DraftManifest.Actor, Selection> pending = new HashMap<>();
    private final BookExporter exporter;
    private final Clock clock;

    Retention(BookExporter exporter, Clock clock) {
        this.exporter = exporter;
        this.clock = clock;
    }

    record Preview(UUID id, String filename, int files, long bytes, UUID token) { }
    private record Entry(Path path, ContentFingerprint fingerprint) { }
    private record Plan(UUID id, Path directory, List<Entry> files) { }
    private record Selection(boolean prune, String target, Plan plan, UUID token, Instant expires) { }

    Preview preview(boolean prune, String target, DraftManifest.Actor actor) throws BookExportException {
        pending.remove(actor);
        pending.values().removeIf(value -> !clock.instant().isBefore(value.expires()));
        try {
            Plan plan = plan(prune, target);
            UUID token = UUID.randomUUID();
            pending.put(actor, new Selection(prune, target, plan, token, clock.instant().plusSeconds(120)));
            return new Preview(plan.id(), plan.files().getFirst().path().getFileName().toString(),
                    plan.files().size(), plan.files().stream().mapToLong(f -> f.fingerprint().utf8Bytes()).sum(), token);
        } catch (IOException ex) {
            throw new BookExportException("Unable to verify all files. Preserve the workflow and check storage.", ex);
        }
    }

    UUID confirm(boolean prune, UUID token, DraftManifest.Actor actor) throws BookExportException {
        Selection selected = pending.remove(actor);
        if (selected == null || !selected.token().equals(token) || selected.prune() != prune
                || !clock.instant().isBefore(selected.expires())) {
            throw new BookExportException("Confirmation expired or invalid. Preview this action again.");
        }
        try {
            return PublicationWriteLock.withExclusiveLock(exporter.settings().publishedDirectory(), () -> {
                Plan plan = plan(prune, selected.target());
                if (!plan.equals(selected.plan())) {
                    throw new BookExportException("The selected files changed. Preview this action again.");
                }
                retain(plan, actor, prune);
                return plan.id();
            });
        } catch (IOException ex) {
            throw new BookExportException("Retention incomplete. Preserve all originals and retained copies. "
                    + "Inspect the retained folder before trying again.", ex);
        }
    }

    private Plan plan(boolean prune, String target) throws IOException, BookExportException {
        ExportSettings settings = exporter.settings();
        for (FileScope scope : FileScope.values()) {
            BookFileStore.requireWorkflowDirectory(scope.directory(settings));
        }
        if (!exporter.recoveryReport().entries().isEmpty()) {
            throw new BookExportException("Resolve the publication recovery journal before retention.");
        }
        DraftManifest record;
        Path text;
        Path metadata;
        Path backup = null;
        if (prune) {
            int days = settings.policy().output().retentionDays();
            if (days == 0) throw new BookExportException("Pruning is disabled. Configure retention-days first.");
            UUID id = HistoryCommandRequest.requireCanonicalUuid(target);
            record = exporter.manifestHistory(id);
            if (record.publicationStatus() != DraftPublicationStatus.PUBLISHED
                    || record.publication().at().isAfter(clock.instant().minus(Duration.ofDays(days)))) {
                throw new BookExportException("Only finalized publications older than the retention period qualify.");
            }
            DraftManifest.Publication published = record.publication();
            text = verifiedHistory(FileScope.ARCHIVE, published.archiveFilename(), id);
            metadata = DraftManifestStore.sidecarPath(text);
            if (published.backupFilename() != null) {
                backup = verifiedHistory(FileScope.BACKUPS, published.backupFilename(), id);
            }
        } else {
            DraftReview review = exporter.reviewDraft(target);
            if (review.integrity() != DraftIntegrity.VERIFIED || !review.tracked()
                    || review.manifest().publicationStatus() != DraftPublicationStatus.STAGED
                    || review.manifest().origin() != DraftOrigin.NATIVE
                    || !Files.notExists(DraftManifestStore.markerPath(review.draftPath()), LinkOption.NOFOLLOW_LINKS)) {
                throw new BookExportException("Only a complete, verified native draft can be discarded.");
            }
            record = review.manifest();
            text = review.draftPath();
            metadata = review.manifestPath();
        }
        UUID id = record.draftId();
        RevisionStore.requireUnlinked(settings.stagingDirectory(), id);
        // Reject duplicate IDs even outside the selected scope, including stale active checkpoints.
        requireUniqueRecord(settings, metadata, record);
        Path directory = text.getParent().resolve(PREFIX + id);
        if (!Files.notExists(directory, LinkOption.NOFOLLOW_LINKS)) {
            throw new BookExportException("A retained copy already exists. Inspect it before continuing.");
        }
        List<Entry> files = new ArrayList<>();
        files.add(entry(text, record.effectiveFingerprint()));
        if (backup != null) files.add(entry(backup, record.publication().backupFingerprint()));
        Path json = BookComponents.path(settings.stagingDirectory(), id);
        if (!Files.notExists(json, LinkOption.NOFOLLOW_LINKS)) files.add(entry(json, null));
        files.add(entry(metadata, null));
        return new Plan(id, directory, List.copyOf(files));
    }

    private Path verifiedHistory(FileScope scope, String filename, UUID id) throws IOException, BookExportException {
        RestoreSource source = exporter.manifestStore().restoreSource(exporter.settings(), scope, filename);
        if (!id.equals(source.draftId())) throw new IOException("Inconsistent history owner.");
        return source.path();
    }

    private static void requireUniqueRecord(ExportSettings settings, Path target, DraftManifest record)
            throws IOException {
        DraftManifestCodec codec = new DraftManifestCodec();
        boolean found = false;
        for (Path directory : List.of(settings.stagingDirectory(), settings.archiveDirectory())) {
            try (var entries = Files.list(directory)) {
                for (Path path : entries.toList()) {
                    String name = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                    if (name.endsWith(DraftManifestStore.CREATION_MARKER_SUFFIX)) {
                        throw new IOException("An incomplete creation requires inspection.");
                    }
                    if (!name.endsWith(DraftManifestStore.MANIFEST_SUFFIX)) continue;
                    DraftManifest other = codec.read(path);
                    if (record.draftId().equals(other.draftId())) {
                        if (found || !target.equals(path) || !record.equals(other)) {
                            throw new IOException("Inconsistent manifest identity.");
                        }
                        found = true;
                    }
                }
            }
        }
        if (!found) throw new IOException("Missing source manifest.");
    }

    private static Entry entry(Path path, ContentFingerprint expected) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > MAX_FILE) {
            throw new IOException("Retention requires regular files of at most 8 MiB each.");
        }
        ContentFingerprint actual = ContentFingerprint.from(path);
        if (expected != null && !actual.equals(expected)) throw new IOException("Source changed.");
        return new Entry(path, actual);
    }

    private void retain(Plan plan, DraftManifest.Actor actor, boolean prune) throws IOException {
        Path directory = Files.createDirectory(plan.directory());
        AtomicMetadataFileStore.forceDirectory(directory.getParent());
        StringBuilder audit = new StringBuilder(prune ? "prune " : "discard ").append(plan.id()).append(' ')
                .append(actor.uuid() == null ? "console" : actor.uuid()).append(' ').append(clock.instant()).append('\n');
        for (Entry entry : plan.files()) {
            audit.append(entry.fingerprint().sha256()).append("  ").append(entry.path().getFileName()).append('\n');
        }
        store.create(directory.resolve("request.log"), audit.toString().getBytes(StandardCharsets.UTF_8));
        for (Entry entry : plan.files()) {
            Path copy = directory.resolve(entry.path().getFileName());
            store.create(copy, store.read(entry.path(), MAX_FILE));
            if (!entry.fingerprint().matches(copy)) throw new IOException("Retained copy mismatch.");
        }
        // Check the whole group after the copy, before removing even the first original.
        for (Entry entry : plan.files()) {
            if (!entry.fingerprint().matches(entry.path())) throw new IOException("Original changed during retention.");
        }
        // The text always leaves first. An interruption can never turn it into an untracked legacy draft.
        for (Entry entry : plan.files()) {
            Path copy = directory.resolve(entry.path().getFileName());
            byte[] expected = store.read(copy, MAX_FILE);
            if (!entry.fingerprint().matches(copy) || !Arrays.equals(expected, store.read(entry.path(), MAX_FILE))) {
                throw new IOException("Original changed during retention.");
            }
            store.delete(entry.path(), expected);
        }
        store.create(directory.resolve("complete.log"), (clock.instant() + "\n").getBytes(StandardCharsets.US_ASCII));
    }
}
