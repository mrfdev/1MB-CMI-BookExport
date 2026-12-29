package com.mrfloris.exportbook;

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
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthorWorkflowTest {
    private static final DraftManifest.Actor AUTHOR = new DraftManifest.Actor(
            ".Writer", UUID.fromString("00000000-0000-0000-0009-000000000123"));
    private static final DraftManifest.Actor RENAMED = new DraftManifest.Actor(".NewName", AUTHOR.uuid());
    private static final DraftManifest.Actor OTHER = new DraftManifest.Actor(".Writer", UUID.randomUUID());
    private static final DraftManifest.Actor CONSOLE = new DraftManifest.Actor("Console", null);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T07:00:00Z"), ZoneOffset.UTC);
    private static final BookSnapshot BOOK = book("A");
    private static final BookSnapshot EDIT = book("A", "B雪");

    @TempDir
    Path root;

    private static BookSnapshot book(String... pages) {
        return new BookSnapshot(false, "", "", "", "", List.of(pages));
    }

    private BookExporter configured(String extra) throws IOException {
        Path folder = Files.createDirectories(root.resolve("plugins/BookExport"));
        Files.writeString(folder.resolve("config.yml"), "config-version: 3\n" + extra);
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        return new BookExporter(WorkflowRuntime.loadSettings(folder, logger, false), logger, CLOCK);
    }

    private static ExportResult stage(BookExporter exporter, String title, DraftManifest.Actor player)
            throws BookExportException {
        return exporter.write(exporter.preview(BOOK, player, title, true), player, true);
    }

    @Test
    void componentSidecarIsOptInPrivateAndNeverCopiedIntoPublishedText() throws Exception {
        BookExporter exporter = configured("component-sidecar: true\n");
        ExportResult staged = stage(exporter, "book", AUTHOR);
        Path json = staged.path().resolveSibling(".bookexport-components-" + staged.draftId() + ".json");
        assertTrue(Files.isRegularFile(json));
        String text = Files.readString(json);
        assertTrue(text.contains("\"pages\":[") && text.contains("\"A\""));
        assertEquals(List.of("book.txt"), exporter.listFiles(FileScope.STAGED));
        exporter.publish("book.txt", PublishCollisionMode.FAIL, CONSOLE);
        assertEquals(text, Files.readString(json));
        assertEquals(List.of("book.txt"), exporter.listFiles(FileScope.PUBLISHED));
        assertFalse(Files.exists(exporter.settings().publishedDirectory().resolve(json.getFileName())));
    }

    @Test
    void componentBytesAndFilesCountAgainstLimitsBeforeTheFirstWrite() throws Exception {
        for (String limits : List.of("max-files: 1", "max-storage-bytes: 30", "max-export-bytes: 30")) {
            BookExporter exporter = configured("component-sidecar: true\n" + limits + "\n");
            assertThrows(BookExportException.class, () -> stage(exporter, "book", AUTHOR));
            try (var files = Files.list(exporter.settings().stagingDirectory())) {
                assertEquals(0, files.count());
            }
        }
        BookExporter limited = configured("component-sidecar: true\nmax-files: 3\n");
        stage(limited, "one", AUTHOR);
        assertThrows(BookExportException.class, () -> stage(limited, "two", AUTHOR));
    }

    @Test
    void mineFiltersByStagerUuidBeforePaginationAndHidesLegacyAdoptions() throws Exception {
        BookExporter exporter = configured("list-page-size: 1\n");
        stage(exporter, "apple", OTHER);
        stage(exporter, "berry", AUTHOR);
        stage(exporter, "cherry", RENAMED);
        Files.writeString(exporter.settings().stagingDirectory().resolve("legacy.txt"), "not mine");
        exporter.approveDraft("legacy.txt", AUTHOR);

        BookExporter.Listing first = exporter.mine(AUTHOR.uuid(), 1);
        assertEquals(2, first.page().pageCount());
        assertEquals(List.of("berry.txt"), first.files());
        assertEquals(Set.of("berry.txt"), first.versions().keySet());
        assertEquals(Set.of("berry.txt"), first.statuses().keySet());
        assertEquals(List.of("cherry.txt"), exporter.mine(RENAMED.uuid(), 3).files());
        assertEquals(List.of("apple.txt"), exporter.mine(OTHER.uuid(), 1).files());
        assertThrows(BookExportException.class, () -> exporter.mine(null, 1));
        assertThrows(BookExportException.class, () -> exporter.mine(AUTHOR.uuid(), 0));
        assertThrows(BookExportException.class, () -> exporter.revise("legacy", EDIT, AUTHOR));
        assertThrows(BookExportException.class, () -> exporter.revise("berry", EDIT, CONSOLE));
        BookExportException foreign = assertThrows(BookExportException.class,
                () -> exporter.revise("apple", EDIT, AUTHOR));
        BookExportException missing = assertThrows(BookExportException.class,
                () -> exporter.revise("pear", EDIT, AUTHOR));
        assertEquals(missing.getMessage(), foreign.getMessage());
    }

    @Test
    void revisionsKeepExactOriginalAndReviewAndRemainLinkedAcrossRestartAndPublication() throws Exception {
        BookExporter exporter = configured("workflow-mode: direct\nfilename-format: 'server_%title%'\n");
        ExportResult original = stage(exporter, "Rules", AUTHOR);
        exporter.requestChanges("server_rules.txt", OTHER);
        byte[] source = Files.readAllBytes(original.path());
        Path metadata = DraftManifestStore.sidecarPath(original.path());
        byte[] reviewed = Files.readAllBytes(metadata);
        DraftVersion expected = exporter.mine(AUTHOR.uuid(), 1).versions().get("server_rules.txt");
        RevisionResult next = exporter.revise("SERVER_RULES", EDIT, RENAMED, expected);

        assertArrayEquals(source, Files.readAllBytes(original.path()));
        assertArrayEquals(reviewed, Files.readAllBytes(metadata));
        assertEquals(FileScope.STAGED, next.export().scope());
        assertEquals("server_rules_1.txt", next.export().path().getFileName().toString());
        assertNotEquals(original.draftId(), next.export().draftId());
        assertEquals(new DraftRevision(original.draftId(), next.export().draftId(), 1, 2,
                next.export().utf8Bytes() - original.utf8Bytes(), CLOCK.instant()), next.revision());
        assertEquals(DraftReviewStatus.UNREVIEWED, exporter.reviewDraft("server_rules_1").manifest().reviewStatus());
        assertEquals(RENAMED, exporter.reviewDraft("server_rules_1").manifest().createdBy());
        assertTrue(exporter.listFiles(FileScope.PUBLISHED).isEmpty());
        assertEquals(List.of("server_rules.txt"), exporter.inbox("superseded", 1).files());
        assertEquals(List.of("server_rules_1.txt"), exporter.inbox("unreviewed", 1).files());
        assertThrows(BookExportException.class, () -> exporter.revise("server_rules", BOOK, RENAMED));
        assertThrows(BookExportException.class, () -> exporter.approveDraft("server_rules", OTHER));
        assertThrows(BookExportException.class, () -> exporter.requestChanges("server_rules", OTHER));

        BookExporter restarted = configured("");
        RevisionResult last = restarted.revise("server_rules_1", BOOK, AUTHOR);
        assertEquals("server_rules_2.txt", last.export().path().getFileName().toString());
        assertThrows(BookExportException.class,
                () -> restarted.publicationPreview("server_rules_1", PublishCollisionMode.FAIL));
        assertThrows(BookExportException.class,
                () -> restarted.publish("server_rules_1", PublishCollisionMode.FAIL, OTHER));
        restarted.approveDraft("server_rules_2", OTHER);
        assertTrue(restarted.publish("server_rules_2", PublishCollisionMode.FAIL, OTHER).complete());
        for (UUID id : List.of(original.draftId(), next.export().draftId(), last.export().draftId())) {
            assertEquals(List.of(next.revision(), last.revision()), restarted.revisions(id));
        }
        assertArrayEquals(reviewed, Files.readAllBytes(metadata));
        assertTrue(restarted.recoveryReport().entries().isEmpty());
    }

    @Test
    void ownerCannotReviseChangedStaleOrRecoveryBlockedDrafts() throws Exception {
        BookExporter exporter = configured("");
        ExportResult draft = stage(exporter, "gate", AUTHOR);
        DraftVersion version = exporter.mine(AUTHOR.uuid(), 1).versions().get("gate.txt");
        exporter.approveDraft("gate", OTHER);
        assertThrows(BookExportException.class, () -> exporter.revise("gate", EDIT, AUTHOR, version));
        byte[] original = Files.readAllBytes(draft.path());
        Files.writeString(draft.path(), "changed");
        assertThrows(BookExportException.class, () -> exporter.revise("gate", EDIT, AUTHOR));
        Files.write(draft.path(), original);
        Files.writeString(exporter.settings().transactionDirectory()
                .resolve(UUID.randomUUID() + PublicationTransactionStore.JOURNAL_SUFFIX), "broken");
        assertThrows(BookExportException.class, () -> exporter.revise("gate", EDIT, AUTHOR));
        assertEquals(List.of("gate.txt"), exporter.listFiles(FileScope.STAGED));
        assertFalse(exporter.superseded(draft.draftId()));
    }

    @Test
    void duplicateIdsAndCorruptOrSymbolicSidecarsNeverGrantOwnership() throws Exception {
        BookExporter exporter = configured("");
        ExportResult draft = stage(exporter, "original", AUTHOR);
        Path sidecar = DraftManifestStore.sidecarPath(draft.path());
        Path directory = exporter.settings().stagingDirectory();
        Files.copy(sidecar, directory.resolve("duplicated.txt" + DraftManifestStore.MANIFEST_SUFFIX));
        Files.writeString(directory.resolve("broken.txt" + DraftManifestStore.MANIFEST_SUFFIX), "broken");
        Files.createSymbolicLink(directory.resolve("blocked.txt" + DraftManifestStore.MANIFEST_SUFFIX), sidecar);
        assertTrue(exporter.mine(AUTHOR.uuid(), 1).files().isEmpty());
        assertThrows(BookExportException.class, () -> exporter.revise("original", EDIT, AUTHOR));
        assertFalse(exporter.superseded(draft.draftId()));
    }

    @Test
    void revisionLinksAreContentFreeAndCorruptionBlocksOriginal() throws Exception {
        BookExporter exporter = configured("");
        ExportResult draft = stage(exporter, "guide", AUTHOR);
        String sentinel = "PRIVATE-NOT-IN-REVISION";
        RevisionResult result = exporter.revise("guide", book(sentinel), AUTHOR);
        Path link = exporter.settings().stagingDirectory().resolve(".bookexport-revision-" + draft.draftId() + ".link");
        assertFalse(Files.readString(link).contains(sentinel));
        assertFalse(result.toString().contains(sentinel));
        Files.writeString(link, "bad");
        assertThrows(BookExportException.class, () -> exporter.revisions(draft.draftId()));
        assertThrows(BookExportException.class, () -> exporter.publish("guide", PublishCollisionMode.FAIL, OTHER));
        assertTrue(Files.exists(draft.path()));
    }

    @Test
    void manifestCreationFailureReleasesOnlyTheUnfinishedRevision() throws Exception {
        BookExporter exporter = configured("");
        ExportResult draft = stage(exporter, "guide", AUTHOR);
        BookSnapshot invalid = new BookSnapshot(true, "Original", "", "a".repeat(4097), "", List.of("edit"));
        assertThrows(BookExportException.class, () -> exporter.revise("guide", invalid, AUTHOR));
        assertEquals(List.of("guide.txt"), exporter.listFiles(FileScope.STAGED));
        assertFalse(exporter.superseded(draft.draftId()));
        assertEquals("guide_1.txt", exporter.revise("guide", EDIT, AUTHOR).export().path().getFileName().toString());
    }

    @Test
    void inboxFiltersBeforePaginationAndVersionsReflectChanges() throws Exception {
        BookExporter exporter = configured("list-page-size: 1\nstrict-approval: true\n");
        stage(exporter, "alpha", AUTHOR);
        stage(exporter, "beta", AUTHOR);
        ExportResult gamma = stage(exporter, "gamma", OTHER);
        Files.writeString(exporter.settings().stagingDirectory().resolve("legacy.txt"), "legacy");
        exporter.requestChanges("alpha", OTHER);
        exporter.approveDraft("beta", OTHER);
        Files.writeString(gamma.path(), "different");
        assertEquals(List.of("alpha.txt"), exporter.inbox("changes", 1).files());
        assertEquals(List.of("beta.txt"), exporter.inbox("approved", 1).files());
        assertEquals(List.of("gamma.txt"), exporter.inbox("changed", 1).files());
        assertEquals(List.of("legacy.txt"), exporter.inbox("legacy", 1).files());
        assertEquals(3, exporter.inbox("blocked", 1).page().pageCount());
        assertTrue(exporter.inbox("unreviewed", 1).files().isEmpty());
        BookExporter.Listing page = exporter.inbox("all", 2);
        DraftVersion old = page.versions().get("beta.txt");
        assertEquals(DraftVersion.from(exporter.reviewDraft("beta")), old);
        exporter.requestChanges("beta", OTHER, old);
        assertThrows(BookExportException.class, () -> exporter.approveDraft("beta", OTHER, old));
        assertEquals(List.of("beta.txt"), exporter.inbox("changes", 2).files());
        assertThrows(BookExportException.class, () -> exporter.inbox("unknown", 1));
    }

    @Test
    void cooldownIsSharedAcrossSuccessfulWritesByUuidButPreviewAndDeniedRequestsAreFree() throws Exception {
        BookExporter exporter = configured("workflow-mode: direct\ncooldown-seconds: 60\nmax-export-bytes: 15\n");
        ExportPreview tooLarge = exporter.preview(EDIT, AUTHOR, "large", true);
        assertThrows(BookExportException.class, () -> exporter.write(tooLarge, AUTHOR, true));
        ExportResult first = stage(exporter, "small", AUTHOR);
        ExportPreview preview = exporter.preview(BOOK, RENAMED, "second", false);
        assertThrows(BookExportException.class, () -> exporter.write(preview, RENAMED, false));
        assertThrows(BookExportException.class, () -> exporter.revise("small", BOOK, RENAMED));
        assertFalse(exporter.superseded(first.draftId()));
        assertEquals(FileScope.STAGED, stage(exporter, "other", OTHER).scope());
        assertTrue(exporter.listFiles(FileScope.PUBLISHED).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"max-files: 2", "max-storage-bytes: 14"})
    void limitsCountOtherScopesAndAllowTheExactBoundary(String limit) throws Exception {
        BookExporter exporter = configured(limit + "\nworkflow-mode: direct\n");
        Files.writeString(exporter.settings().archiveDirectory().resolve("old.TXT"), "1");
        Files.writeString(exporter.settings().backupDirectory().resolve("ignored.properties"), "not text");
        ExportResult first = stage(exporter, "small", AUTHOR);
        assertEquals(13, first.utf8Bytes());
        assertThrows(BookExportException.class, () -> exporter.revise("small", BOOK, AUTHOR));
        assertThrows(BookExportException.class, () -> stage(exporter, "more", OTHER));
        assertThrows(BookExportException.class,
                () -> exporter.write(exporter.preview(BOOK, OTHER, "direct", false), OTHER, false));
        assertThrows(BookExportException.class, () -> exporter.enforceLimits(null, 1));
        assertEquals(List.of("small.txt"), exporter.listFiles(FileScope.STAGED));
        assertTrue(exporter.listFiles(FileScope.PUBLISHED).isEmpty());
        assertFalse(exporter.superseded(first.draftId()));
    }

    @Test
    void markupWarningsExcludeGeneratedMarkersAndNeverReturnText() throws Exception {
        BookExporter exporter = configured("");
        String sentinel = "do_not_show_me";
        BookSnapshot input = book("<NextPage>\n<C>" + sentinel + "</C>\n%player_name%", "<Hidden> <H>test</H>");
        MarkupWarnings expected = new MarkupWarnings(2, 2, 1);
        assertEquals(expected, MarkupWarnings.scan(input));
        ExportResult first = exporter.write(exporter.preview(input, AUTHOR, "warnings", true), AUTHOR, true);
        assertEquals(expected, exporter.markup("warnings"));
        assertEquals(5, expected.total());
        assertFalse(exporter.markup("warnings").toString().contains(sentinel));
        DraftReview stale = exporter.reviewDraft("warnings");
        Files.writeString(first.path(), "changed");
        assertThrows(BookExportException.class, () -> MarkupWarnings.scan(stale, exporter.settings()));
        Files.write(first.path(), new byte[]{(byte) 0xff});
        assertThrows(BookExportException.class, () -> exporter.markup("warnings"));
    }
}
