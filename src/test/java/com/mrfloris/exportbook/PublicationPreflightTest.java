package com.mrfloris.exportbook;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static com.mrfloris.exportbook.PublishCollisionMode.FAIL;
import static com.mrfloris.exportbook.PublishCollisionMode.REPLACE_WITH_BACKUP;
import static com.mrfloris.exportbook.PublishCollisionMode.UNIQUE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicationPreflightTest {
    static final Instant NOW = Instant.parse("2026-12-28T07:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    static final DraftManifest.Actor STAFF = new DraftManifest.Actor("Staff", UUID.randomUUID());
    static final String NAME = "guide.txt";

    @TempDir
    Path root;

    private final DraftManifestStore manifests = new DraftManifestStore(CLOCK);
    private ExportSettings settings;
    private PublicationTransactionStore transactions;
    private PublicationCoordinator coordinator;
    private Path staged;
    private Path live;

    @BeforeEach
    void setUp() throws Exception {
        settings = workflow(root, WorkflowPolicy.DEFAULT);
        transactions = new PublicationTransactionStore(settings.transactionDirectory(), CLOCK);
        coordinator = new PublicationCoordinator(CLOCK, manifests, transactions);
        staged = Files.writeString(settings.stagingDirectory().resolve(NAME), "draft");
        live = settings.publishedDirectory().resolve(NAME);
    }

    static ExportSettings workflow(Path root, WorkflowPolicy policy) throws IOException {
        return new ExportSettings(3, false, WorkflowMode.STAGED,
                Files.createDirectories(root.resolve("staged")), Files.createDirectories(root.resolve("live")),
                Files.createDirectories(root.resolve("archive")), Files.createDirectories(root.resolve("backups")),
                Files.createDirectories(root.resolve("transactions")), FAIL, "%title%", true, 96,
                true, "<NextPage>", false, "<AutoPage>", false, ColorMode.CMI, 10, false, policy);
    }

    private DraftReview stage(boolean legacy) throws IOException {
        return legacy ? manifests.inspect(staged)
                : manifests.createNative(staged, NAME, STAFF, "Author", 1, 5, NOW);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void collisionAndMissingReplacementNeverRecordImplicitApproval(boolean legacy) throws Exception {
        DraftReview before = stage(legacy);
        assertThrows(BookExportException.class, () -> coordinator.publish(settings, NAME, REPLACE_WITH_BACKUP, STAFF));
        Files.writeString(live, "original");
        assertThrows(BookExportException.class, () -> coordinator.preview(settings, NAME, FAIL));
        assertThrows(BookExportException.class, () -> coordinator.publish(settings, NAME, FAIL, STAFF));
        assertEquals(before, manifests.inspect(staged));
        assertEquals("original", Files.readString(live));
        assertTrue(transactions.scan().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void globalAndScopedRecoveryBlocksPrecedeAnyAdoption(boolean legacy) throws Exception {
        DraftReview before = stage(legacy);
        PublicationTransaction journal = transactions.create(PublicationTransaction.prepared(
                UUID.randomUUID(), NOW, UUID.randomUUID(), 2L, STAFF, FAIL, NAME, NAME, NAME,
                "previous.txt", null, before.actualFingerprint(), null,
                PublicationTransaction.workflowRootsSha256(settings.stagingDirectory(), settings.publishedDirectory(),
                        settings.archiveDirectory(), settings.backupDirectory(), settings.transactionDirectory())));
        assertFalse(coordinator.recoveryReport(settings).hasGlobalBlocker());
        assertThrows(BookExportException.class, () -> coordinator.preview(settings, NAME, FAIL));
        assertThrows(BookExportException.class, () -> coordinator.publish(settings, NAME, FAIL, STAFF));
        assertEquals(before, manifests.inspect(staged));
        assertEquals(journal, transactions.list().getFirst());
        Path journalPath = Files.writeString(transactions.pathFor(journal.transactionId()), "invalid");
        assertTrue(coordinator.recoveryReport(settings).hasGlobalBlocker());
        assertThrows(BookExportException.class, () -> coordinator.publish(settings, NAME, FAIL, STAFF));
        assertEquals(before, manifests.inspect(staged));
        assertEquals("invalid", Files.readString(journalPath));
        assertFalse(Files.exists(live));
    }

    @Test
    void previewPlansNewAndReplacementNamesWithoutReservingFilesOrRecreatingDirectories() throws Exception {
        DraftReview legacy = stage(true);
        assertEquals(live, coordinator.preview(settings, NAME, FAIL).publishedPath());
        Files.writeString(live, "original");
        assertEquals(live.resolveSibling("guide_1.txt"), coordinator.preview(settings, NAME, UNIQUE).publishedPath());
        PublicationPlan replacement = coordinator.preview(settings, NAME, REPLACE_WITH_BACKUP);
        assertEquals(live, replacement.publishedPath());
        assertEquals(settings.backupDirectory(), replacement.backupPath().getParent());
        assertFalse(Files.exists(replacement.backupPath()));
        assertFalse(Files.exists(replacement.archivePath()));
        assertFalse(Files.exists(settings.publishedDirectory().resolve(PublicationWriteLock.FILENAME)));
        assertEquals(legacy, manifests.inspect(staged));
        assertTrue(transactions.scan().isEmpty());
        Files.delete(settings.archiveDirectory());
        assertThrows(BookExportException.class, () -> coordinator.preview(settings, NAME, UNIQUE));
        assertFalse(Files.exists(settings.archiveDirectory()));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void strictPolicyRejectsUnreviewedAndPreviouslyImplicitDrafts(boolean legacy) throws Exception {
        ExportSettings strict = workflow(root, new WorkflowPolicy(true, false, 0, 0, 0, 0, Map.of()));
        DraftReview before = stage(legacy);
        assertThrows(BookExportException.class, () -> coordinator.preview(strict, NAME, FAIL));
        assertThrows(BookExportException.class, () -> coordinator.publish(strict, NAME, FAIL, STAFF));
        assertEquals(before, manifests.inspect(staged));
        DraftReview implicit = manifests.verifyOrAdoptBeforePublish(staged, STAFF);
        assertEquals(DraftListStatus.IMPLICITLY_APPROVED, DraftListStatus.from(implicit));
        assertFalse(DraftListStatus.from(implicit).publishSuggestionAllowed(true));
        assertTrue(DraftListStatus.from(implicit).publishSuggestionAllowed(false));
        assertThrows(BookExportException.class, () -> coordinator.publish(strict, NAME, FAIL, STAFF));
        DraftReview explicit = manifests.approve(staged, STAFF, DraftVersion.from(implicit));
        assertTrue(DraftListStatus.from(explicit).publishSuggestionAllowed(true));
        assertTrue(coordinator.publish(strict, NAME, FAIL, STAFF, DraftVersion.from(explicit)).complete());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void staleSuggestionsDoNotActOnEditedContent(boolean legacy) throws Exception {
        DraftVersion expected = DraftVersion.from(stage(legacy));
        assertEquals(expected, DraftVersion.parse(expected.encoded()));
        assertTrue(expected.encoded().matches("[A-Za-z0-9_-]+"));
        assertThrows(IllegalArgumentException.class, () -> DraftVersion.parse(expected.encoded() + "="));
        assertThrows(IllegalArgumentException.class, () -> DraftVersion.parse("!"));
        Files.writeString(staged, "edited");
        DraftReview edited = manifests.inspect(staged);
        assertThrows(DraftManifestStore.ReviewRejected.class, () -> manifests.approve(staged, STAFF, expected));
        assertThrows(DraftManifestStore.ReviewRejected.class, () -> manifests.requestChanges(staged, STAFF, expected));
        assertThrows(BookExportException.class, () -> coordinator.publish(settings, NAME, FAIL, STAFF, expected));
        assertEquals(edited, manifests.inspect(staged));
        assertFalse(Files.exists(live));
    }

    @Test
    void identicalBytesWithNewReviewOrReusedFilenameInvalidateSuggestion() throws Exception {
        DraftReview original = stage(false);
        DraftVersion expected = DraftVersion.from(original);
        DraftReview approved = manifests.approve(staged, STAFF, expected);
        assertThrows(DraftManifestStore.ReviewRejected.class, () -> manifests.requestChanges(staged, STAFF, expected));
        assertThrows(BookExportException.class, () -> coordinator.publish(settings, NAME, FAIL, STAFF, expected));
        assertTrue(coordinator.publish(settings, NAME, FAIL, STAFF, DraftVersion.from(approved)).complete());
        Files.writeString(staged, "draft");
        DraftReview next = stage(false);
        assertNotEquals(original.manifest().draftId(), next.manifest().draftId());
        assertThrows(DraftManifestStore.ReviewRejected.class, () -> manifests.approve(staged, STAFF, expected));
        assertThrows(BookExportException.class, () -> coordinator.publish(settings, NAME, UNIQUE, STAFF, expected));
        assertEquals(next, manifests.inspect(staged));
    }

    @Test
    void supersededDraftCannotBeChangedApprovedOrPublished() throws Exception {
        DraftReview original = stage(false);
        RevisionStore.link(settings.stagingDirectory(),
                new DraftRevision(original.manifest().draftId(), UUID.randomUUID(), 0, 1, 1, NOW));
        assertThrows(DraftManifestStore.ReviewRejected.class, () -> manifests.approve(staged, STAFF));
        assertThrows(DraftManifestStore.ReviewRejected.class, () -> manifests.requestChanges(staged, STAFF));
        assertThrows(BookExportException.class, () -> coordinator.preview(settings, NAME, FAIL));
        assertThrows(BookExportException.class, () -> coordinator.publish(settings, NAME, FAIL, STAFF));
        assertEquals(original, manifests.inspect(staged));
    }
}
