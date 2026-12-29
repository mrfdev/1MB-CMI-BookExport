package com.mrfloris.exportbook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static com.mrfloris.exportbook.PublicationPreflightTest.CLOCK;
import static com.mrfloris.exportbook.PublicationPreflightTest.NOW;
import static com.mrfloris.exportbook.PublicationPreflightTest.STAFF;
import static com.mrfloris.exportbook.PublicationPreflightTest.workflow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RevisionStoreTest {
    private static final BookSnapshot BOOK = new BookSnapshot(false, "", "", "", "", List.of("First"));
    @TempDir
    Path root;
    private BookExporter exporter;
    private Path staging;
    private ExportResult first;

    @BeforeEach
    void setUp() throws Exception {
        ExportSettings settings = workflow(root, WorkflowPolicy.DEFAULT);
        exporter = new BookExporter(settings, Logger.getAnonymousLogger(), CLOCK);
        staging = settings.stagingDirectory();
        first = exporter.write(exporter.preview(BOOK, STAFF, "guide", true), STAFF, true);
    }

    @Test
    void interruptedRevisionRemainsBlockedAndReportsMissingSuccessorWithoutCleanup() throws Exception {
        UUID missing = UUID.randomUUID();
        RevisionStore.link(staging, new DraftRevision(first.draftId(), missing, 0, 0, 0L, NOW));
        Path marker = Files.createFile(DraftManifestStore.markerPath(staging.resolve("guide_1.txt")));
        BookExporter restarted = new BookExporter(exporter.settings(), Logger.getAnonymousLogger(), CLOCK);
        BookExportException failure = assertThrows(BookExportException.class, () -> restarted.revisions(first.draftId()));
        assertTrue(failure.getMessage().contains(missing.toString()));
        assertTrue(failure.getMessage().contains("creation marker"));
        assertTrue(Files.exists(marker));
        assertTrue(restarted.superseded(first.draftId()));
        assertThrows(BookExportException.class, () -> restarted.publish("guide", PublishCollisionMode.FAIL, STAFF));
    }

    @Test
    void unrelatedCorruptionDoesNotHideVerifiedStagedAndArchivedEndpoints() throws Exception {
        RevisionResult next = exporter.revise("guide", BOOK, STAFF);
        UUID other = UUID.randomUUID();
        Files.writeString(staging.resolve(".bookexport-revision-" + other + ".link"), "invalid");
        assertThrows(BookExportException.class, () -> exporter.revisions(other));
        assertEquals(List.of(next.revision()), exporter.revisions(first.draftId()));
        PublishResult published = exporter.publish("guide_1", PublishCollisionMode.FAIL, STAFF);
        assertEquals(List.of(next.revision()), exporter.revisions(first.draftId()));
        Files.writeString(published.archivedPath(), "changed");
        assertThrows(BookExportException.class, () -> exporter.revisions(first.draftId()));
    }

    @Test
    void duplicatePredecessorOrMalformedLinkInTheSelectedChainCannotBeIgnored() throws Exception {
        RevisionResult next = exporter.revise("guide", BOOK, STAFF);
        UUID other = UUID.randomUUID();
        RevisionStore.link(staging, new DraftRevision(other, next.export().draftId(), 0, 0, 0L, NOW));
        assertThrows(BookExportException.class, () -> exporter.revisions(first.draftId()));
        Files.writeString(staging.resolve(".bookexport-revision-" + other + ".link"),
                "v1 " + other + " " + next.export().draftId() + " corrupt");
        assertThrows(BookExportException.class, () -> exporter.revisions(first.draftId()));
    }

    @Test
    void aLinkBetweenDifferentOwnersFailsClosed() throws Exception {
        DraftManifest.Actor stranger = new DraftManifest.Actor("Other", UUID.randomUUID());
        ExportResult foreign = exporter.write(exporter.preview(BOOK, stranger, "other", true), stranger, true);
        RevisionStore.link(staging, new DraftRevision(first.draftId(), foreign.draftId(), 0, 0, 0L, NOW));
        assertThrows(BookExportException.class, () -> exporter.revisions(foreign.draftId()));
    }
}
