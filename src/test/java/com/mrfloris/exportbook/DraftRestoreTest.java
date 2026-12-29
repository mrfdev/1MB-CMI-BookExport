package com.mrfloris.exportbook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static com.mrfloris.exportbook.PublicationPreflightTest.CLOCK;
import static com.mrfloris.exportbook.PublicationPreflightTest.NAME;
import static com.mrfloris.exportbook.PublicationPreflightTest.STAFF;
import static com.mrfloris.exportbook.PublicationPreflightTest.workflow;
import static com.mrfloris.exportbook.PublishCollisionMode.FAIL;
import static com.mrfloris.exportbook.PublishCollisionMode.REPLACE_WITH_BACKUP;
import static com.mrfloris.exportbook.PublishCollisionMode.UNIQUE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DraftRestoreTest {
    @TempDir
    Path root;

    private BookExporter exporter;
    private ExportSettings settings;
    private PublishResult history;
    private Path staged;
    private Path live;
    private String archive;

    @BeforeEach
    void setUp() throws Exception {
        settings = workflow(root, WorkflowPolicy.DEFAULT);
        exporter = new BookExporter(settings, Logger.getAnonymousLogger(), CLOCK);
        staged = Files.writeString(settings.stagingDirectory().resolve(NAME), "Original archive text\n");
        live = Files.writeString(settings.publishedDirectory().resolve(NAME), "Backup text\r\n");
        history = exporter.publish(NAME, REPLACE_WITH_BACKUP, STAFF);
        archive = history.archivedPath().getFileName().toString();
        Files.writeString(live, "Newest live text");
    }

    @ParameterizedTest
    @EnumSource(value = FileScope.class, names = {"ARCHIVE", "BACKUPS"})
    void restoreIsFreshUnreviewedAndRequiresABackedUpReplacementEvenAfterRestart(FileScope scope)
            throws Exception {
        Path source = scope == FileScope.ARCHIVE ? history.archivedPath() : history.backupPath();
        ContentFingerprint original = ContentFingerprint.from(source);
        ExportResult restored = DraftRestore.stage(exporter, scope, source.getFileName().toString(),
                new DraftManifest.Actor("Console", null));
        assertEquals(staged, restored.path());
        assertEquals(FileScope.STAGED, restored.scope());
        assertEquals(original.sha256(), restored.sha256());
        assertNotEquals(history.manifest().draftId(), restored.draftId());
        assertEquals(original, ContentFingerprint.from(staged));
        assertFalse(Files.exists(DraftManifestStore.markerPath(staged)));
        assertEquals("Newest live text", Files.readString(live));
        assertTrue(exporter.recoveryReport().entries().isEmpty());

        BookExporter restarted = new BookExporter(settings, Logger.getAnonymousLogger(), CLOCK);
        DraftReview pending = restarted.reviewDraft(NAME);
        assertEquals(DraftOrigin.RESTORED, pending.manifest().origin());
        assertEquals(DraftReviewStatus.UNREVIEWED, pending.manifest().reviewStatus());
        assertEquals(DraftListStatus.RESTORE_PENDING, DraftListStatus.from(pending));
        assertThrows(BookExportException.class, () -> restarted.publish(NAME, REPLACE_WITH_BACKUP, STAFF));
        DraftReview approved = restarted.approveDraft(NAME, STAFF, DraftVersion.from(pending));
        assertEquals(DraftListStatus.RESTORE_APPROVED, DraftListStatus.from(approved));
        assertTrue(DraftListStatus.from(approved).publishSuggestionAllowed(true));
        assertThrows(BookExportException.class, () -> restarted.publicationPreview(NAME, FAIL));
        assertThrows(BookExportException.class, () -> restarted.publish(NAME, UNIQUE, STAFF));
        assertEquals("Newest live text", Files.readString(live));
        PublishResult published = restarted.publish(NAME, REPLACE_WITH_BACKUP, STAFF, DraftVersion.from(approved));
        assertTrue(published.complete());
        assertNotEquals(history.backupPath(), published.backupPath());
        assertEquals("Newest live text", Files.readString(published.backupPath()));
        assertEquals(original, ContentFingerprint.from(source));
        assertEquals(original, ContentFingerprint.from(live));
        assertEquals(original, ContentFingerprint.from(published.archivedPath()));
        assertEquals(2, restarted.manifestHistory().size());
        assertTrue(restarted.recoveryReport().entries().isEmpty());
    }

    @Test
    void restoresRejectUnverifiedFilesEditedCopiesAndWrongScopes() throws Exception {
        assertThrows(BookExportException.class, () -> DraftRestore.stage(exporter, FileScope.PUBLISHED, NAME, STAFF));
        assertThrows(BookExportException.class, () -> DraftRestore.stage(exporter, FileScope.ARCHIVE, "../" + archive, STAFF));
        Files.writeString(settings.archiveDirectory().resolve("unmanaged.txt"), "untracked");
        assertThrows(BookExportException.class, () -> DraftRestore.stage(exporter, FileScope.ARCHIVE, "unmanaged", STAFF));
        Files.writeString(history.backupPath(), "modified backup");
        assertThrows(BookExportException.class, () -> DraftRestore.stage(exporter, FileScope.BACKUPS,
                history.backupPath().getFileName().toString(), STAFF));
        Files.writeString(history.archivedPath(), "modified archive");
        assertThrows(BookExportException.class, () -> DraftRestore.stage(exporter, FileScope.ARCHIVE, archive, STAFF));
        assertFalse(Files.exists(staged));
        assertEquals("Newest live text", Files.readString(live));
    }

    @Test
    void changedRestoredTextCannotBeReapprovedAsAnExactRestore() throws Exception {
        DraftRestore.stage(exporter, FileScope.ARCHIVE, archive, STAFF);
        Files.writeString(staged, "edited after restore");
        assertEquals(DraftListStatus.RESTORE_CHANGED, DraftListStatus.from(exporter.reviewDraft(NAME)));
        assertThrows(BookExportException.class, () -> exporter.approveDraft(NAME, STAFF));
        assertThrows(BookExportException.class, () -> exporter.publish(NAME, REPLACE_WITH_BACKUP, STAFF));
        assertEquals("Newest live text", Files.readString(live));
    }

    @Test
    void collisionNeverOverwritesOrCreatesASuffixedDraft() throws Exception {
        Path collision = Files.writeString(staged.resolveSibling("GUIDE.TXT"), "someone else's draft");
        assertThrows(BookExportException.class, () -> DraftRestore.stage(exporter, FileScope.ARCHIVE, archive, STAFF));
        assertEquals("someone else's draft", Files.readString(collision));
        assertEquals(1, exporter.listFiles(FileScope.STAGED).size());
        assertFalse(Files.exists(DraftManifestStore.sidecarPath(staged)));
        assertFalse(Files.exists(DraftManifestStore.markerPath(staged)));
    }

    @Test
    void missingLiveFileAndUnresolvedJournalBlockRestoration() throws Exception {
        Files.delete(live);
        assertThrows(BookExportException.class, () -> DraftRestore.stage(exporter, FileScope.ARCHIVE, archive, STAFF));
        assertFalse(Files.exists(staged));
        Files.writeString(live, "still live");
        Path journal = new PublicationTransactionStore(settings.transactionDirectory()).pathFor(UUID.randomUUID());
        Files.writeString(journal, "corrupt");
        assertThrows(BookExportException.class, () -> DraftRestore.stage(exporter, FileScope.ARCHIVE, archive, STAFF));
        assertEquals("corrupt", Files.readString(journal));
        assertFalse(Files.exists(staged));
        assertEquals("still live", Files.readString(live));
    }

    @Test
    void exportSizeLimitAppliesBeforeCreatingRestoreFiles() throws Exception {
        ExportSettings limited = workflow(root, new WorkflowPolicy(false, false, 0, 3, 0, 0, Map.of()));
        BookExporter restricted = new BookExporter(limited, Logger.getAnonymousLogger(), CLOCK);
        assertThrows(BookExportException.class, () -> DraftRestore.stage(restricted, FileScope.ARCHIVE, archive, STAFF));
        assertFalse(Files.exists(staged));
        assertFalse(Files.exists(DraftManifestStore.markerPath(staged)));
        assertEquals("Newest live text", Files.readString(live));
    }
}
