package com.mrfloris.exportbook;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** One immutable configuration for rendering and serial workflow I/O. No server objects cross this boundary. */
final class BookExporter {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH-mm-ss", Locale.ROOT);
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);
    private static final Pattern FILENAME_PLACEHOLDER = Pattern.compile(
            "%(?:title|book_title|author|player|uuid|date|time|timestamp|pages)%"
    );

    private final ExportSettings settings;
    private final Logger logger;
    private final Clock clock;
    private final DraftManifestStore manifestStore;
    private final PublicationCoordinator publicationCoordinator;

    BookExporter(ExportSettings settings, Logger logger, Clock clock) {
        this.settings = settings;
        this.logger = logger;
        this.clock = clock;
        this.manifestStore = new DraftManifestStore(clock);
        PublicationTransactionStore transactionStore = new PublicationTransactionStore(
                settings.transactionDirectory(),
                clock
        );
        this.publicationCoordinator = new PublicationCoordinator(
                clock,
                manifestStore,
                transactionStore
        );
    }

    ExportSettings settings() {
        return settings;
    }

    ExportPreview preview(BookSnapshot book, DraftManifest.Actor player, String requestedTitle, boolean forceStage)
            throws BookExportException {
        if (book.pages().isEmpty()) {
            throw new BookExportException("The held book has no pages to export.");
        }

        String resolvedTitle = resolveTitle(book, requestedTitle);
        Instant createdAt = clock.instant();
        LocalDateTime exportedAt = LocalDateTime.ofInstant(createdAt, clock.getZone());
        Map<String, String> placeholders = filenamePlaceholders(player, book, resolvedTitle, exportedAt);
        String templatedName = replacePlaceholders(settings.filenameFormat(), placeholders);
        String filenameBase = FilenameSanitizer.sanitize(
                templatedName,
                settings.maximumFilenameLength(),
                settings.lowercaseFilenames()
        );
        if (filenameBase.isBlank()) {
            throw new BookExportException("The configured filename template produced an empty filename.");
        }

        if (settings.exportScope(forceStage) == FileScope.STAGED) {
            filenameBase = FilenameSanitizer.appendCollisionSuffix(filenameBase, "",
                    settings.maximumFilenameLength(), DraftManifestStore.MANIFEST_SUFFIX,
                    DraftManifestStore.CREATION_MARKER_SUFFIX);
        }

        String content = BookTextRenderer.render(player.name(), book, exportedAt, settings);
        int bytes = content.getBytes(StandardCharsets.UTF_8).length;
        return new ExportPreview(book, resolvedTitle, filenameBase, content, bytes, createdAt);
    }

    ExportResult write(ExportPreview preview, DraftManifest.Actor player, boolean forceStage)
            throws BookExportException {
        FileScope scope = settings.exportScope(forceStage);
        Path path;
        DraftManifest manifest = null;
        try {
            PublicationWriteLock.Operation<Path> writeOperation = () -> BookFileStore.writeUnique(
                    settings.exportDestination(forceStage),
                    preview.filenameBase(),
                    preview.content(),
                    settings.maximumFilenameLength(),
                    scope == FileScope.STAGED ? DraftManifestStore.MANIFEST_SUFFIX : null,
                    scope == FileScope.STAGED ? DraftManifestStore.CREATION_MARKER_SUFFIX : null
            );
            path = scope == FileScope.PUBLISHED
                    ? PublicationWriteLock.withExclusiveLock(
                            settings.publishedDirectory(),
                            writeOperation
                    )
                    : writeOperation.run();
            if (scope == FileScope.STAGED) {
                try {
                    DraftReview review = manifestStore.createNative(
                            path,
                            preview.filenameBase() + ".txt",
                            player,
                            preview.book().plainAuthor(),
                            preview.book().pageCount(),
                            preview.book().utf16Units(),
                            preview.createdAt()
                    );
                    manifest = review.manifest();
                } catch (IOException exception) {
                    try {
                        Files.deleteIfExists(path);
                        Files.deleteIfExists(DraftManifestStore.markerPath(path));
                    } catch (IOException cleanupException) {
                        exception.addSuppressed(cleanupException);
                    }
                    throw exception;
                }
            }
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Unable to write a BookExport " + scope.key() + " file.", exception);
            throw new BookExportException("Unable to write the " + scope.key() + " file. Check the server log.", exception);
        }

        if (settings.debugLogging()) {
            logger.info((scope == FileScope.STAGED ? "Staged " : "Published directly ")
                    + path.getFileName()
                    + " for " + player.name()
                    + " (pages=" + preview.book().pageCount()
                    + ", utf16Units=" + preview.book().utf16Units()
                    + ", bytes=" + preview.utf8Bytes()
                    + ", manifest=" + (manifest == null ? "none" : manifest.draftId()) + ")");
        }
        return new ExportResult(
                path,
                scope,
                preview.book().pageCount(),
                preview.book().utf16Units(),
                preview.utf8Bytes(),
                manifest == null ? null : manifest.draftId(),
                manifest == null ? null : manifest.contentFingerprint().sha256()
        );
    }

    List<String> listFiles(FileScope scope) throws BookExportException {
        Path directory = scope.directory(settings);
        try {
            return BookFileStore.listTextFiles(directory);
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Unable to list BookExport " + scope.key() + " files.", exception);
            throw new BookExportException("Unable to list " + scope.displayName() + ". Check the server log.", exception);
        }
    }

    record Listing(ListPage page, List<String> files, Map<String, DraftListStatus> statuses) {
    }

    Listing listing(ListCommandRequest request) throws BookExportException {
        List<String> files = listFiles(request.scope());
        ListPage page = ListPage.calculate(files.size(), request.page(), settings.listPageSize());
        List<String> visible = List.copyOf(files.subList(page.fromIndex(), page.toIndex()));
        Map<String, DraftListStatus> statuses = new HashMap<>();
        if (request.scope() == FileScope.STAGED) {
            for (String file : visible) {
                try {
                    statuses.put(file, DraftListStatus.from(reviewDraft(file)));
                } catch (BookExportException exception) {
                    statuses.put(file, DraftListStatus.CORRUPT);
                }
            }
        }
        return new Listing(page, visible, Map.copyOf(statuses));
    }

    DraftReview reviewDraft(String stagedFilename) throws BookExportException {
        Path stagedPath = resolveStagedPath(stagedFilename);
        try {
            return manifestStore.inspect(stagedPath);
        } catch (IOException exception) {
            throw manifestFailure("inspect", stagedPath, exception);
        }
    }

    DraftReview approveDraft(
            String stagedFilename,
            DraftManifest.Actor reviewer
    ) throws BookExportException {
        Path stagedPath = resolveStagedPath(stagedFilename);
        try {
            DraftReview review = manifestStore.approve(stagedPath, reviewer);
            logReviewDecision(review, reviewer, "approved");
            return review;
        } catch (IOException exception) {
            throw manifestFailure("approve", stagedPath, exception);
        }
    }

    DraftReview requestChanges(
            String stagedFilename,
            DraftManifest.Actor reviewer
    ) throws BookExportException {
        Path stagedPath = resolveStagedPath(stagedFilename);
        try {
            DraftReview review = manifestStore.requestChanges(stagedPath, reviewer);
            logReviewDecision(review, reviewer, "changes-requested");
            return review;
        } catch (IOException exception) {
            throw manifestFailure("record changes for", stagedPath, exception);
        }
    }

    List<DraftManifest> manifestHistory() throws BookExportException {
        try {
            return manifestStore.listHistoryMetadata(
                    settings.stagingDirectory(),
                    settings.archiveDirectory()
            );
        } catch (IOException exception) {
            logger.warning("Unable to list BookExport manifest history: " + safeMessage(exception));
            throw new BookExportException("Unable to list manifest history. Check the server log.", exception);
        }
    }

    DraftManifest manifestHistory(UUID draftId) throws BookExportException {
        try {
            Optional<DraftManifest> match = manifestStore.findHistoryById(
                    settings.stagingDirectory(),
                    settings.publishedDirectory(),
                    settings.archiveDirectory(),
                    draftId
            );
            return match.orElseThrow(() -> new BookExportException(
                    "No manifest history record uses ID " + draftId + '.'
            ));
        } catch (IOException exception) {
            logger.warning("Unable to find BookExport manifest history: " + safeMessage(exception));
            throw new BookExportException("Unable to inspect manifest history. Check the server log.", exception);
        }
    }

    ManifestHealth manifestHealth() throws BookExportException {
        Path staging = settings.stagingDirectory();
        List<String> stagedFiles = listFiles(FileScope.STAGED);
        Set<String> pairedSidecars = new HashSet<>();
        int managed = 0;
        int untracked = 0;
        int unreviewed = 0;
        int approved = 0;
        int changesRequested = 0;
        int modified = 0;
        int publicationPending = 0;
        int errors = 0;

        for (String filename : stagedFiles) {
            Path draft = staging.resolve(filename);
            Path sidecar = DraftManifestStore.sidecarPath(draft);
            if (Files.exists(sidecar, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                pairedSidecars.add(sidecar.getFileName().toString().toLowerCase(Locale.ROOT));
            }
            try {
                DraftReview review = manifestStore.inspect(draft);
                if (!review.tracked()) {
                    untracked++;
                    continue;
                }
                managed++;
                if (review.integrity() == DraftIntegrity.CONTENT_CHANGED) {
                    modified++;
                }
                DraftManifest manifest = review.manifest();
                if (manifest.publicationStatus() == DraftPublicationStatus.PUBLISHED_ARCHIVE_PENDING) {
                    publicationPending++;
                }
                switch (manifest.reviewStatus()) {
                    case UNREVIEWED -> unreviewed++;
                    case APPROVED -> approved++;
                    case CHANGES_REQUESTED -> changesRequested++;
                }
            } catch (IOException exception) {
                errors++;
            }
        }

        int sidecarCount;
        int creationMarkerCount;
        try (Stream<Path> paths = Files.list(staging)) {
            List<String> workflowNames = paths
                    .map(Path::getFileName)
                    .map(Path::toString)
                    .toList();
            sidecarCount = Math.toIntExact(workflowNames.stream()
                    .map(name -> name.toLowerCase(Locale.ROOT))
                    .filter(name -> name.endsWith(DraftManifestStore.MANIFEST_SUFFIX))
                    .filter(name -> !pairedSidecars.contains(name))
                    .count());
            creationMarkerCount = Math.toIntExact(workflowNames.stream()
                    .filter(name -> name.toLowerCase(Locale.ROOT).endsWith(
                            DraftManifestStore.CREATION_MARKER_SUFFIX
                    ))
                    .count());
        } catch (IOException | ArithmeticException exception) {
            throw new BookExportException("Unable to inspect manifest sidecars. Check the server log.", exception);
        }

        int publishedHistory = -1;
        boolean historyAvailable = true;
        try {
            publishedHistory = Math.toIntExact(manifestStore.listHistoryMetadata(
                            settings.stagingDirectory(),
                            settings.archiveDirectory()
                    ).stream()
                    .filter(manifest -> manifest.publicationStatus() == DraftPublicationStatus.PUBLISHED)
                    .count());
        } catch (IOException | ArithmeticException exception) {
            historyAvailable = false;
            errors++;
        }
        return new ManifestHealth(
                managed,
                untracked,
                unreviewed,
                approved,
                changesRequested,
                modified,
                publicationPending,
                sidecarCount,
                creationMarkerCount,
                errors,
                publishedHistory,
                historyAvailable
        );
    }

    PublishResult publish(
            String stagedFilename,
            PublishCollisionMode collisionMode,
            DraftManifest.Actor actor
    ) throws BookExportException {
        PublishResult result;
        try {
            result = publicationCoordinator.publish(
                    settings,
                    stagedFilename,
                    collisionMode,
                    actor
            );
        } catch (BookExportException exception) {
            if (exception.getCause() instanceof DraftManifestStore.ReviewRejected) {
                logger.info("Publication declined by draft review: "
                        + boundedSingleLineMessage(exception.getMessage(), "review required"));
            } else if (exception.getCause() != null) {
                logger.log(
                        Level.SEVERE,
                        "Reviewed BookExport publication did not complete: "
                                + boundedSingleLineMessage(exception.getMessage(), "publication failed"),
                        exception
                );
            } else if (settings.debugLogging()) {
                logger.info("Rejected reviewed publication: "
                        + boundedSingleLineMessage(exception.getMessage(), "validation failed"));
            }
            throw exception;
        }

        logger.info((result.complete() ? "Published staged file " : "Publication requires recovery for ")
                + result.stagedPath().getFileName()
                + " as " + result.publishedPath().getFileName()
                + " by " + actor.name()
                + " (collisionMode=" + collisionMode.key()
                + ", backup=" + filenameOrNone(result.backupPath())
                + ", archive=" + filenameOrNone(result.archivedPath())
                + ", manifest=" + (result.manifest() == null
                ? "recovery-pending" : result.manifest().draftId())
                + ", checksum=" + (result.manifest() == null
                ? "recovery-pending" : result.manifest().effectiveFingerprint().sha256()) + ')');
        if (result.hasArchiveWarning()) {
            logger.warning(result.archiveWarning());
        }
        if (result.hasManifestWarning()) {
            logger.warning(result.manifestWarning());
        }
        return result;
    }

    PublicationRecoveryReport recoveryReport() {
        return publicationCoordinator.recoveryReport(settings);
    }

    private Path resolveStagedPath(String stagedFilename) throws BookExportException {
        try {
            return BookFileStore.resolveStagedFile(settings.stagingDirectory(), stagedFilename);
        } catch (IOException exception) {
            logger.warning("Unable to resolve a staged BookExport file: " + safeMessage(exception));
            throw new BookExportException("Unable to access the staged file. Check the server log.", exception);
        }
    }

    private BookExportException manifestFailure(String action, Path stagedPath, IOException exception) {
        logger.warning("Unable to " + action + " BookExport draft "
                + stagedPath.getFileName() + ": " + safeMessage(exception));
        return new BookExportException(safeMessage(exception), exception);
    }

    private void logReviewDecision(
            DraftReview review,
            DraftManifest.Actor actor,
            String decision
    ) {
        DraftManifest manifest = review.manifest();
        logger.info("Draft " + manifest.draftId() + " ("
                + review.draftPath().getFileName() + ") marked " + decision
                + " by " + actor.name()
                + " (checksum=" + manifest.reviewDecision().fingerprint().sha256() + ")");
    }

    private static String safeMessage(IOException exception) {
        return boundedSingleLineMessage(exception.getMessage(), "manifest operation failed");
    }

    private static String boundedSingleLineMessage(String message, String fallback) {
        if (message == null || message.isBlank()) {
            return fallback;
        }
        StringBuilder safe = new StringBuilder(Math.min(message.length(), 240));
        message.codePoints().limit(240).forEach(codePoint -> {
            int type = Character.getType(codePoint);
            if (Character.isISOControl(codePoint)
                    || type == Character.FORMAT
                    || type == Character.LINE_SEPARATOR
                    || type == Character.PARAGRAPH_SEPARATOR) {
                safe.append(' ');
            } else {
                safe.appendCodePoint(codePoint);
            }
        });
        String normalized = safe.toString().trim();
        return normalized.isEmpty() ? fallback : normalized;
    }

    private String resolveTitle(BookSnapshot book, String requestedTitle) throws BookExportException {
        if (requestedTitle != null && !requestedTitle.isBlank()) {
            return requestedTitle.trim();
        }
        if (!book.plainTitle().isBlank()) {
            return book.plainTitle();
        }
        throw new BookExportException("This book has no signed title. Repeat the command with a title.");
    }

    private Map<String, String> filenamePlaceholders(
            DraftManifest.Actor player,
            BookSnapshot book,
            String resolvedTitle,
            LocalDateTime exportedAt
    ) {
        Map<String, String> values = new HashMap<>();
        values.put("%title%", resolvedTitle);
        values.put("%book_title%", book.plainTitle().isBlank() ? "untitled" : book.plainTitle());
        values.put("%author%", book.plainAuthor().isBlank() ? "unknown" : book.plainAuthor());
        values.put("%player%", player.name());
        values.put("%uuid%", player.uuid().toString());
        values.put("%date%", DATE.format(exportedAt));
        values.put("%time%", TIME.format(exportedAt));
        values.put("%timestamp%", TIMESTAMP.format(exportedAt));
        values.put("%pages%", Integer.toString(book.pageCount()));
        return values;
    }

    static String replacePlaceholders(String template, Map<String, String> values) {
        Matcher matcher = FILENAME_PLACEHOLDER.matcher(template);
        StringBuilder output = new StringBuilder(template.length());
        while (matcher.find()) {
            String replacement = values.getOrDefault(matcher.group(), matcher.group());
            matcher.appendReplacement(output, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    private static String filenameOrNone(Path path) {
        return path == null ? "none" : path.getFileName().toString();
    }

}
