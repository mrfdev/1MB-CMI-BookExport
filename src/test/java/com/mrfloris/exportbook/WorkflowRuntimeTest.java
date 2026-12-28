package com.mrfloris.exportbook;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowRuntimeTest {
    private static final Logger LOGGER = Logger.getAnonymousLogger();
    private static final DraftManifest.Actor AUTHOR = new DraftManifest.Actor(
            ".TestWriter", UUID.fromString("123e4567-e89b-42d3-a456-426614174000"));
    private static final BookSnapshot BOOK = new BookSnapshot(
            false, "", "", "", "", List.of("Unicode 雪", "%cmi_user_display_name%"));

    @TempDir
    Path root;

    private Path folder() {
        return root.resolve("plugins/BookExport");
    }

    private Path configure(String yaml) throws IOException {
        return Files.writeString(Files.createDirectories(folder()).resolve("config.yml"), yaml);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "config-version: 1\n", "config-version: 2\n"})
    void existingLegacySettingsStayDirectWithoutRewritingOrMovingData(String version) throws Exception {
        Path config = configure(version + "exported-books-directory: legacy\nworkflow-mode: staged\n");
        byte[] before = Files.readAllBytes(config);
        Path previous = Files.writeString(Files.createDirectories(folder().resolve("legacy")).resolve("old.txt"), "old");
        BookExporter exporter = WorkflowRuntime.load(folder(), LOGGER, true).exporter();
        assertTrue(exporter.settings().directCompatibilityMode());
        assertEquals(WorkflowMode.DIRECT, exporter.settings().workflowMode());
        assertEquals(FileScope.PUBLISHED, write(exporter, "old", false).scope());
        assertEquals(FileScope.STAGED, write(exporter, "old", true).scope());
        assertEquals("old", Files.readString(previous));
        assertArrayEquals(before, Files.readAllBytes(config));
        assertFalse(Files.exists(root.resolve("plugins/CMI")));
    }

    @Test
    void filenameVariablesUseTheCapturedPlayerBookAndSingleTimestamp() throws Exception {
        configure("config-version: 3\nmaximum-filename-length: 160\nlowercase-filenames: false\n"
                + "filename-format: '%title%_%book_title%_%author%_%player%_%uuid%_%date%_%time%_%timestamp%_%pages%'\n");
        Clock clock = Clock.fixed(Instant.parse("2026-12-27T13:08:11Z"), ZoneOffset.UTC);
        BookExporter exporter = new BookExporter(WorkflowRuntime.loadSettings(folder(), LOGGER, false), LOGGER, clock);
        BookSnapshot signed = new BookSnapshot(true, "Original", "", "Writer", "", List.of("a", "b"));
        ExportPreview preview = exporter.preview(signed, AUTHOR, "Requested", false);
        assertEquals("Requested_Original_Writer_.TestWriter_" + AUTHOR.uuid()
                + "_2026-12-27_13-08-11_20261227-130811_2", preview.filenameBase());
        assertEquals(clock.instant(), preview.createdAt());
        assertTrue(exporter.listFiles(FileScope.STAGED).isEmpty());
    }

    @Test
    void freshConfigStagesAndRequiresTitleForUnsignedBooks() throws Exception {
        BookExporter exporter = WorkflowRuntime.load(folder(), LOGGER, true).exporter();
        assertFalse(exporter.settings().directCompatibilityMode());
        assertEquals(WorkflowMode.STAGED, exporter.settings().workflowMode());
        assertEquals(3, exporter.settings().configVersion());
        assertEquals(root.resolve("plugins/CMI/CustomText").toRealPath(), exporter.settings().publishedDirectory());
        for (boolean forced : List.of(false, true)) {
            BookExportException failure = assertThrows(BookExportException.class, () -> write(exporter, null, forced));
            assertEquals("This book has no signed title. Repeat the command with a title.", failure.getMessage());
        }
        assertTrue(exporter.listFiles(FileScope.STAGED).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"config-version: 0", "config-version: 4", "config-version: 3\nworkflow-mode: wrong",
            "config-version: 3\nstaging-directory: ../outside", "config-version: 3\nbackup-directory: archive",
            "config-version: 3\narchive-directory: staging/nested", "config-version: 3\npublish-collision-mode: bad"})
    void rejectedReloadKeepsPriorWorkflowAndConfigurationBytes(String yaml) throws Exception {
        BookExporter prior = WorkflowRuntime.load(folder(), LOGGER, true).exporter();
        Path config = configure(yaml);
        assertThrows(IllegalArgumentException.class, () -> WorkflowRuntime.load(folder(), LOGGER, false));
        assertEquals(yaml, Files.readString(config));
        assertEquals(FileScope.STAGED, write(prior, "still-safe", false).scope());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "# empty\n", "config-version: bad", "config-version: [broken"})
    void malformedConfigDoesNotSilentlyEnableDirectWrites(String yaml) throws Exception {
        Path config = configure(yaml);
        assertThrows(IOException.class, () -> WorkflowRuntime.load(folder(), LOGGER, true));
        assertEquals(yaml, Files.readString(config));
        assertFalse(Files.exists(root.resolve("plugins/CMI")));
    }

    @Test
    void missingReloadFileIsNotRecreatedAndSymlinkIsRejected() throws Exception {
        Files.createDirectories(folder());
        Path config = folder().resolve("config.yml");
        assertThrows(IOException.class, () -> WorkflowRuntime.load(folder(), LOGGER, false));
        assertFalse(Files.exists(config));
        Path external = Files.writeString(root.resolve("external.yml"), "config-version: 3\n");
        Files.createSymbolicLink(config, external);
        assertThrows(IOException.class, () -> WorkflowRuntime.load(folder(), LOGGER, true));
        assertEquals("config-version: 3\n", Files.readString(external));
    }

    @ParameterizedTest
    @ValueSource(strings = {"雪", "𐐀"})
    void longUnicodeNamesLeaveRoomForAllCompanionsAndExactArchiveId(String unit) throws Exception {
        configure("config-version: 3\nmaximum-filename-length: 160\nlowercase-filenames: false\n");
        BookExporter exporter = WorkflowRuntime.load(folder(), LOGGER, false).exporter();
        String title = unit.repeat(160);
        ExportPreview preview = exporter.preview(BOOK, AUTHOR, title, false);
        ExportResult first = write(exporter, title, false);
        ExportResult second = write(exporter, title, false);
        assertEquals(preview.filenameBase() + ".txt", first.path().getFileName().toString());
        assertTrue(second.path().getFileName().toString().endsWith("_1.txt"));
        for (ExportResult draft : List.of(first, second)) {
            checkComponent(DraftManifestStore.sidecarPath(draft.path()));
            checkComponent(DraftManifestStore.markerPath(draft.path()));
            assertFalse(Files.exists(DraftManifestStore.markerPath(draft.path())));
            String name = draft.path().getFileName().toString();
            assertEquals(AUTHOR, exporter.reviewDraft(name).manifest().createdBy());
            exporter.approveDraft(name, AUTHOR);
            PublishResult outcome = exporter.publish(name, PublishCollisionMode.FAIL, AUTHOR);
            assertTrue(outcome.complete());
            checkComponent(DraftManifestStore.sidecarPath(outcome.archivedPath()));
            assertTrue(Files.isRegularFile(DraftManifestStore.sidecarPath(outcome.archivedPath())));
            assertTrue(outcome.archivedPath().getFileName().toString().matches(".+_[0-9a-f-]{36}\\.txt"));
            assertEquals(preview.content(), Files.readString(outcome.archivedPath()));
            assertEquals(preview.content(), Files.readString(outcome.publishedPath()));
        }
        assertTrue(exporter.recoveryReport().entries().isEmpty());
        assertEquals(2, exporter.manifestHistory().size());
    }

    @Test
    void directAndReviewedWritesShareTheSameLockWithoutBypassingReview() throws Exception {
        configure("config-version: 3\nworkflow-mode: direct\n");
        BookExporter exporter = WorkflowRuntime.load(folder(), LOGGER, false).exporter();
        ExportResult draft = write(exporter, "held", true);
        exporter.approveDraft("held.txt", AUTHOR);
        PublicationWriteLock.withExclusiveLock(exporter.settings().publishedDirectory(), () -> {
            assertThrows(BookExportException.class, () -> write(exporter, "held", false));
            assertThrows(BookExportException.class,
                    () -> exporter.publish("held.txt", PublishCollisionMode.FAIL, AUTHOR));
            return null;
        });
        assertTrue(exporter.listFiles(FileScope.PUBLISHED).isEmpty());
        assertTrue(exporter.recoveryReport().entries().isEmpty());
        assertTrue(Files.isRegularFile(draft.path()));
        Files.writeString(draft.path(), "changed after approval");
        assertThrows(BookExportException.class,
                () -> exporter.publish("held.txt", PublishCollisionMode.FAIL, AUTHOR));
        assertTrue(exporter.listFiles(FileScope.PUBLISHED).isEmpty());
    }

    @Test
    void reviewRefusalIsAnAuditEventButDamagedMetadataStillRaisesAnError() throws Exception {
        List<LogRecord> events = new ArrayList<>();
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord record) {
                events.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        BookExporter exporter = WorkflowRuntime.load(folder(), logger, true).exporter();
        ExportResult draft = write(exporter, "gate", false);
        exporter.requestChanges("gate.txt", AUTHOR);
        assertThrows(BookExportException.class, () -> exporter.publish("gate.txt", PublishCollisionMode.FAIL, AUTHOR));
        assertEquals(Level.INFO, events.getLast().getLevel());
        assertTrue(events.getLast().getMessage().contains("requested changes"));
        exporter.approveDraft("gate.txt", AUTHOR);
        Files.writeString(draft.path(), "private change");
        assertThrows(BookExportException.class, () -> exporter.publish("gate.txt", PublishCollisionMode.FAIL, AUTHOR));
        assertEquals(Level.INFO, events.getLast().getLevel());
        assertTrue(events.getLast().getMessage().contains("content_changed"));
        Files.writeString(DraftManifestStore.sidecarPath(draft.path()), "bad=true");
        assertThrows(BookExportException.class, () -> exporter.publish("gate.txt", PublishCollisionMode.FAIL, AUTHOR));
        assertEquals(Level.SEVERE, events.getLast().getLevel());
        assertTrue(events.stream().noneMatch(event -> event.getMessage().contains("private change")));
        assertTrue(exporter.listFiles(FileScope.PUBLISHED).isEmpty());
    }

    @Test
    void suggestionsAndPageHealthAreSnapshotsAndNeverAuthorizeLaterWrites() throws Exception {
        BookExporter exporter = WorkflowRuntime.load(folder(), LOGGER, true).exporter();
        ExportResult draft = write(exporter, "one", false);
        WorkflowSuggestions suggestions = WorkflowSuggestions.read(exporter, exporter.recoveryReport());
        assertEquals(List.of("one.txt"), suggestions.staged());
        assertTrue(suggestions.history().isEmpty(), "An unpublished draft is not publication history.");
        assertThrows(UnsupportedOperationException.class, () -> suggestions.staged().clear());
        assertEquals(DraftListStatus.UNREVIEWED, exporter.listing(new ListCommandRequest(FileScope.STAGED, 1))
                .statuses().get("one.txt"));
        exporter.requestChanges("one.txt", AUTHOR);
        assertThrows(BookExportException.class, () -> exporter.publish("one.txt", PublishCollisionMode.FAIL, AUTHOR));
        exporter.approveDraft("one.txt", AUTHOR);
        exporter.publish("one.txt", PublishCollisionMode.FAIL, AUTHOR);
        assertEquals(List.of(draft.draftId().toString()),
                WorkflowSuggestions.read(exporter, exporter.recoveryReport()).history());
        assertEquals(List.of("one.txt"), suggestions.staged());
        write(exporter, "two", false);
        exporter.requestChanges("two.txt", AUTHOR);
        Files.writeString(exporter.settings().stagingDirectory().resolve("orphan.txt.BOOKEXPORT-MANIFEST.PROPERTIES"), "bad");
        WorkflowStatus status = WorkflowStatus.inspect(exporter);
        assertEquals(1, status.manifests().orphanSidecars());
        assertEquals(1, status.manifests().changesRequested());
    }

    private static ExportResult write(BookExporter exporter, String title, boolean force) throws BookExportException {
        return exporter.write(exporter.preview(BOOK, AUTHOR, title, force), AUTHOR, force);
    }

    private static void checkComponent(Path path) {
        assertTrue(path.getFileName().toString().getBytes(StandardCharsets.UTF_8).length <= 255);
    }
}
