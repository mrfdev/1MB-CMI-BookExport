package com.mrfloris.exportbook;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class RetentionTest {
    private static final DraftManifest.Actor AUTHOR = new DraftManifest.Actor(".writer", UUID.randomUUID());
    private static final DraftManifest.Actor STAFF = new DraftManifest.Actor("staff", UUID.randomUUID());
    private static final BookSnapshot BOOK = new BookSnapshot(false, "", "", "", "", List.of("test text"));
    private static final Clock NOW = Clock.fixed(Instant.parse("2026-12-29T10:00:00Z"), ZoneOffset.UTC);

    @TempDir Path root;

    private BookExporter configured(int days, Clock clock) throws Exception {
        Files.writeString(root.resolve("config.yml"), "config-version: 3\nexported-books-directory: published\n"
                + "retention-days: " + days + "\ncomponent-sidecar: true\n");
        Logger logger = Logger.getAnonymousLogger();
        return new BookExporter(WorkflowRuntime.loadSettings(root, logger, false), logger, clock);
    }

    private ExportResult stage(BookExporter exporter) throws Exception {
        return exporter.write(exporter.preview(BOOK, AUTHOR, "Rules", true), AUTHOR, true);
    }

    @Test
    void discardIsReadOnlyUntilConfirmedOnceByTheSameReviewer() throws Exception {
        BookExporter exporter = configured(0, NOW);
        ExportResult staged = stage(exporter);
        Path metadata = DraftManifestStore.sidecarPath(staged.path());
        byte[] manifest = Files.readAllBytes(metadata);
        Retention service = exporter.retention();
        Retention.Preview plan = service.preview(false, "Rules", STAFF);
        assertEquals(3, plan.files());
        assertEquals(staged.draftId(), plan.id());
        assertThrows(BookExportException.class, () -> service.confirm(false, plan.token(), AUTHOR));
        assertArrayEquals(manifest, Files.readAllBytes(metadata));
        assertTrue(Files.exists(staged.path()));
        assertEquals(plan.id(), service.confirm(false, plan.token(), STAFF));
        assertFalse(Files.exists(staged.path()));
        assertFalse(Files.exists(metadata));
        Path held = root.resolve("staging/.bookexport-retained-" + plan.id());
        assertEquals("<AutoPage>\ntest text\n", Files.readString(held.resolve("rules.txt")));
        assertArrayEquals(manifest, Files.readAllBytes(held.resolve(metadata.getFileName())));
        assertTrue(Files.exists(BookComponents.path(held, plan.id())));
        assertTrue(Files.exists(held.resolve("complete.log")));
        String receipt = Files.readString(held.resolve("request.log"));
        assertFalse(receipt.contains("test text"));
        assertTrue(receipt.contains(STAFF.uuid().toString()));
        for (Path file : List.of(held.resolve("rules.txt"), held.resolve(metadata.getFileName()),
                BookComponents.path(held, plan.id()))) {
            assertTrue(receipt.contains(ContentFingerprint.from(file).sha256() + "  " + file.getFileName()));
        }
        assertTrue(exporter.mine(AUTHOR.uuid(), 1).files().isEmpty());
        assertThrows(BookExportException.class, () -> service.confirm(false, plan.token(), STAFF));
    }

    @Test
    void expiryAndConcurrentEditsToOnlyThePrivateCopyRequireFreshConsent() throws Exception {
        var clock = new Clock() {
            Instant at = NOW.instant();
            public Instant instant() { return at; }
            public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            public Clock withZone(java.time.ZoneId zone) { return Clock.fixed(at, zone); }
        };
        BookExporter exporter = configured(30, clock);
        var result = stage(exporter);
        var service = exporter.retention();
        var first = service.preview(false, "rules", STAFF);
        clock.at = clock.instant().plusSeconds(120);
        assertThrows(BookExportException.class, () -> service.confirm(false, first.token(), STAFF));
        var second = service.preview(false, "rules", STAFF);
        Path companion = BookComponents.path(root.resolve("staging"), result.draftId());
        Files.writeString(companion, "changed");
        assertThrows(BookExportException.class, () -> service.confirm(false, second.token(), STAFF));
        assertEquals("changed", Files.readString(companion));
        assertTrue(Files.isRegularFile(result.path()));
        assertFalse(Files.exists(root.resolve("staging/.bookexport-retained-" + result.draftId())));
    }

    @Test
    void editedLinkedUntrackedAndUnrecoverableDraftsAreProtected() throws Exception {
        BookExporter exporter = configured(3, NOW);
        ExportResult draft = stage(exporter);
        var plan = exporter.retention().preview(false, "rules", STAFF);
        exporter.approveDraft("rules", STAFF);
        assertThrows(BookExportException.class, () -> exporter.retention().confirm(false, plan.token(), STAFF));
        assertTrue(Files.exists(draft.path()));
        RevisionResult next = exporter.revise("rules", BOOK, AUTHOR);
        for (String name : List.of("rules", next.export().path().getFileName().toString())) {
            assertThrows(BookExportException.class, () -> exporter.retention().preview(false, name, STAFF));
        }
        Files.writeString(root.resolve("staging/manual.txt"), "not managed");
        assertThrows(BookExportException.class, () -> exporter.retention().preview(false, "manual", STAFF));
        Files.writeString(root.resolve("transactions/" + UUID.randomUUID() + ".bookexport-transaction.properties"), "bad");
        ExportResult another = stage(exporter);
        assertThrows(BookExportException.class, () -> exporter.retention().preview(false,
                another.path().getFileName().toString(), STAFF));
        assertTrue(Files.isRegularFile(another.path()));
    }

    @Test
    void pruningRequiresAgeAndKeepsTheEntireArchiveBackupAndReviewBundle() throws Exception {
        BookExporter writer = configured(0, NOW);
        var draft = stage(writer);
        String id = draft.draftId().toString();
        Files.writeString(root.resolve("published/rules.txt"), "previous live");
        PublishResult published = writer.publish("rules", PublishCollisionMode.REPLACE_WITH_BACKUP, STAFF);
        assertThrows(BookExportException.class, () -> writer.retention().preview(true, id, STAFF));
        BookExporter young = configured(30, Clock.offset(NOW, Duration.ofDays(29)));
        assertThrows(BookExportException.class, () -> young.retention().preview(true, id, STAFF));
        BookExporter aged = configured(30, Clock.offset(NOW, Duration.ofDays(31)));
        var plan = aged.retention().preview(true, id, STAFF);
        assertEquals(4, plan.files());
        Files.writeString(published.backupPath(), "changed");
        assertThrows(BookExportException.class, () -> aged.retention().confirm(true, plan.token(), STAFF));
        assertTrue(Files.isRegularFile(published.archivedPath()));
        Files.writeString(published.backupPath(), "previous live");
        var updated = aged.retention().preview(true, id, STAFF);
        aged.retention().confirm(true, updated.token(), STAFF);
        Path held = root.resolve("archive/.bookexport-retained-" + id);
        assertEquals("previous live", Files.readString(held.resolve(published.backupPath().getFileName())));
        assertTrue(Files.exists(DraftManifestStore.sidecarPath(held.resolve(published.archivedPath().getFileName()))));
        assertEquals("<AutoPage>\ntest text\n", Files.readString(published.publishedPath()));
        assertTrue(aged.manifestHistory().isEmpty());
        assertTrue(aged.listFiles(FileScope.BACKUPS).isEmpty());
    }
}
