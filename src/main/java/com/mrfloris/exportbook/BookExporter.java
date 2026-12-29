package com.mrfloris.exportbook;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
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
    private final ExportLimits limits;
    private final Retention retention;

    Retention retention() {
        return retention;
    }

    BookExporter(ExportSettings settings, Logger logger, Clock clock) {
        this.settings = settings;
        this.logger = logger;
        this.clock = clock;
        this.limits = new ExportLimits(settings, clock);
        this.retention = new Retention(this, clock);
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

    DraftManifestStore manifestStore() {
        return manifestStore;
    }

    ExportPreview preview(BookSnapshot book, DraftManifest.Actor player, String requestedTitle, boolean forceStage)
            throws BookExportException {
        if (player.uuid() == null) {
            throw new BookExportException("A verified player UUID is required to export a held book.");
        }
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
        return write(preview, player, forceStage, null, null);
    }

    void enforceLimits(UUID player, int utf8Bytes) throws BookExportException {
        limits.check(player, utf8Bytes);
    }

    void recordExport(UUID player) {
        limits.record(player);
    }

    private ExportResult write(ExportPreview preview, DraftManifest.Actor player, boolean forceStage,
                               DraftReview previous, DraftRevision revision) throws BookExportException {
        if (player.uuid() == null) {
            throw new BookExportException("A verified player UUID is required to export a held book.");
        }
        FileScope scope = settings.exportScope(forceStage);
        byte[] components = scope == FileScope.STAGED && settings.policy().output().componentSidecar()
                ? BookComponents.encode(preview.book()) : null;
        Path path;
        DraftManifest manifest = null;
        try {
            PublicationWriteLock.Operation<Path> writeOperation = () -> {
                limits.check(player.uuid(), preview.utf8Bytes(), components == null ? 0 : components.length);
                return BookFileStore.writeUnique(
                        settings.exportDestination(forceStage),
                        preview.filenameBase(),
                        preview.content(),
                        settings.maximumFilenameLength(),
                        scope == FileScope.STAGED ? DraftManifestStore.MANIFEST_SUFFIX : null,
                        scope == FileScope.STAGED ? DraftManifestStore.CREATION_MARKER_SUFFIX : null
                );
            };
            path = scope == FileScope.PUBLISHED
                    ? PublicationWriteLock.withExclusiveLock(
                            settings.publishedDirectory(),
                            writeOperation
                    )
                    : writeOperation.run();
            if (scope == FileScope.STAGED) {
                boolean linked = false;
                Path componentPath = null;
                try {
                    DraftManifestStore writer = manifestStore;
                    if (revision != null) {
                        if (!previous.equals(manifestStore.inspect(previous.draftPath()))
                                || recoveryReport().blocksPublication(revision.current(),
                                path.getFileName().toString(), path.getFileName().toString())) {
                            throw new IOException("Revision state changed while staging.");
                        }
                        // The new text is still protected by its creation marker. Block the older draft
                        // durably before the new manifest can become visible to publishers.
                        RevisionStore.link(settings.stagingDirectory(), revision);
                        linked = true;
                        writer = new DraftManifestStore(clock, revision::current, new DraftManifestCodec());
                    }
                    if (components != null) {
                        UUID id = revision == null ? UUID.randomUUID() : revision.current();
                        Path target = BookComponents.path(settings.stagingDirectory(), id);
                        new AtomicMetadataFileStore().create(target, components);
                        componentPath = target;
                        writer = new DraftManifestStore(clock, () -> id, new DraftManifestCodec());
                    }
                    DraftReview review = writer.createNative(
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
                        if (componentPath != null) {
                            new AtomicMetadataFileStore().delete(componentPath, components);
                        }
                        Files.deleteIfExists(path);
                        Files.deleteIfExists(DraftManifestStore.markerPath(path));
                        if (linked) {
                            RevisionStore.undoUnfinishedLink(settings.stagingDirectory(), revision);
                        }
                    } catch (IOException cleanupException) {
                        exception.addSuppressed(cleanupException);
                    }
                    if (revision != null) {
                        throw new BookExportException("Revision was interrupted. Ask staff to inspect both drafts "
                                + "and the revision link before retrying.", exception);
                    }
                    throw exception;
                }
            }
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Unable to write a BookExport " + scope.key() + " file.", exception);
            throw new BookExportException("Unable to write the " + scope.key() + " file. Check the server log.", exception);
        }

        recordExport(player.uuid());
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

    RevisionResult revise(String filename, BookSnapshot book, DraftManifest.Actor player)
            throws BookExportException {
        return revise(filename, book, player, null);
    }

    RevisionResult revise(String filename, BookSnapshot book, DraftManifest.Actor player, DraftVersion expected)
            throws BookExportException {
        try {
            return PublicationWriteLock.withExclusiveLock(settings.publishedDirectory(), () -> {
                DraftReview source = ownedDraft(filename, player.uuid());
                if (expected != null && !expected.equals(DraftVersion.from(source))) {
                    throw new BookExportException("The selected draft has changed. Check your drafts again.");
                }
                DraftManifest manifest = source.manifest();
                if (superseded(manifest.draftId())) {
                    throw new BookExportException("This draft has been superseded. Revise the newest draft instead.");
                }
                if (recoveryReport().blocksPublication(manifest.draftId(), manifest.stagedFilename(),
                        manifest.stagedFilename())) {
                    throw new BookExportException("Revision is blocked pending publication recovery. Contact staff.");
                }
                if (book.pages().isEmpty()) {
                    throw new BookExportException("The held book has no pages to export.");
                }

                // Reuse the original name even after a configuration change. Do not expand it as a new title.
                String intended = manifest.intendedFilename();
                String base = FilenameSanitizer.sanitize(intended.substring(0, intended.length() - 4),
                        settings.maximumFilenameLength(), false);
                if (base.isBlank()) {
                    throw new BookExportException("The original draft name cannot be reused.");
                }
                base = FilenameSanitizer.appendCollisionSuffix(base, "", settings.maximumFilenameLength(),
                        DraftManifestStore.MANIFEST_SUFFIX, DraftManifestStore.CREATION_MARKER_SUFFIX);
                Instant now = clock.instant();
                String content = BookTextRenderer.render(player.name(), book,
                        LocalDateTime.ofInstant(now, clock.getZone()), settings);
                ExportPreview preview = new ExportPreview(book, base, base, content,
                        content.getBytes(StandardCharsets.UTF_8).length, now);
                DraftRevision revision = DraftRevision.between(manifest, UUID.randomUUID(), preview);
                return new RevisionResult(write(preview, player, true, source, revision), revision);
            });
        } catch (IOException exception) {
            throw new BookExportException("Cannot safely lock the workflow for revision.", exception);
        }
    }

    private DraftReview ownedDraft(String filename, UUID owner) throws BookExportException {
        Map<String, DraftManifest> owned = DraftOwnership.owned(settings, owner);
        DraftManifest selected = owned.get(BookFileStore.normalizeRequestedTextFilename(filename));
        if (selected != null) {
            DraftReview review;
            try {
                review = reviewDraft(filename);
            } catch (BookExportException ignored) {
                throw unavailableDraft();
            }
            if (selected.equals(review.manifest()) && review.integrity() == DraftIntegrity.VERIFIED) {
                return review;
            }
        }
        throw unavailableDraft();
    }

    private static BookExportException unavailableDraft() {
        return new BookExportException("No verified, editable draft of yours matches that filename.");
    }

    List<DraftRevision> revisions(UUID draftId) throws BookExportException {
        try {
            return RevisionStore.history(settings, draftId);
        } catch (IOException exception) {
            throw new BookExportException("Unable to verify revision history. Preserve staging and archive. "
                    + "Check the revision links, creation markers, manifests and recovery journal before retrying.",
                    exception);
        }
    }

    boolean superseded(UUID draftId) throws BookExportException {
        try {
            return RevisionStore.isSuperseded(settings.stagingDirectory(), draftId);
        } catch (IOException exception) {
            throw new BookExportException("Unable to verify draft revision status.", exception);
        }
    }

    MarkupWarnings markup(String stagedFilename) throws BookExportException {
        return MarkupWarnings.scan(reviewDraft(stagedFilename), settings);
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

    record Listing(ListPage page, List<String> files, Map<String, DraftListStatus> statuses,
                   Map<String, DraftVersion> versions) {
        Listing {
            files = List.copyOf(files);
            statuses = Map.copyOf(statuses);
            versions = Map.copyOf(versions);
        }
    }

    Listing listing(ListCommandRequest request) throws BookExportException {
        List<String> files = listFiles(request.scope());
        ListPage page = ListPage.calculate(files.size(), request.page(), settings.listPageSize());
        List<String> visible = List.copyOf(files.subList(page.fromIndex(), page.toIndex()));
        if (request.scope() != FileScope.STAGED) {
            return new Listing(page, visible, Map.of(), Map.of());
        }
        return stagedListing(visible, null, "all", page, request.page());
    }

    Listing mine(UUID owner, int page) throws BookExportException {
        Map<String, DraftManifest> owned = DraftOwnership.owned(settings, owner);
        return stagedListing(List.copyOf(owned.keySet()), owned, "all", null, page);
    }

    Listing inbox(String filter, int page) throws BookExportException {
        if (page < 1) {
            throw new BookExportException("Page must be a positive number.");
        }
        String scope = filter.toLowerCase(Locale.ROOT);
        if (scope.equals("all")) {
            return listing(new ListCommandRequest(FileScope.STAGED, page));
        }
        if (!Set.of("unreviewed", "changes", "approved", "changed", "legacy", "blocked", "superseded")
                .contains(scope)) {
            throw new BookExportException("Unknown review inbox filter.");
        }
        return stagedListing(listFiles(FileScope.STAGED), null, scope, null, page);
    }

    private Listing stagedListing(List<String> candidates, Map<String, DraftManifest> owned, String filter,
                                  ListPage existingPage, int requestedPage) throws BookExportException {
        if (requestedPage < 1) {
            throw new BookExportException("Page must be a positive number.");
        }
        List<String> files = new ArrayList<>();
        Map<String, DraftListStatus> statuses = new HashMap<>();
        Map<String, DraftVersion> versions = new HashMap<>();
        for (String name : candidates) {
            DraftListStatus status;
            DraftVersion version = null;
            try {
                DraftReview review = reviewDraft(name);
                if (owned != null && (!owned.get(name).equals(review.manifest())
                        || review.integrity() == DraftIntegrity.ASSOCIATION_MISMATCH
                        || review.integrity() == DraftIntegrity.DRAFT_MISSING)) {
                    continue;
                }
                status = review.tracked() && superseded(review.manifest().draftId())
                        ? DraftListStatus.SUPERSEDED : DraftListStatus.from(review);
                if (review.actualFingerprint() != null) {
                    version = DraftVersion.from(review);
                }
            } catch (BookExportException ignored) {
                if (owned != null) {
                    continue;
                }
                status = DraftListStatus.CORRUPT;
            }
            if (matchesFilter(status, filter)) {
                files.add(name);
                statuses.put(name, status);
                if (version != null) {
                    versions.put(name, version);
                }
            }
        }
        if (existingPage != null) {
            return new Listing(existingPage, files, statuses, versions);
        }
        ListPage page = ListPage.calculate(files.size(), requestedPage, settings.listPageSize());
        List<String> visible = files.subList(page.fromIndex(), page.toIndex());
        Set<String> names = Set.copyOf(visible);
        statuses.keySet().retainAll(names);
        versions.keySet().retainAll(names);
        return new Listing(page, visible, statuses, versions);
    }

    private boolean matchesFilter(DraftListStatus status, String filter) {
        return switch (filter) {
            case "all" -> true;
            case "unreviewed" -> status == DraftListStatus.UNREVIEWED || status == DraftListStatus.RESTORE_PENDING;
            case "changes" -> status == DraftListStatus.CHANGES_REQUESTED;
            case "approved" -> status == DraftListStatus.APPROVED || status == DraftListStatus.RESTORE_APPROVED
                    || status == DraftListStatus.IMPLICITLY_APPROVED;
            case "changed" -> status == DraftListStatus.CONTENT_CHANGED || status == DraftListStatus.RESTORE_CHANGED;
            case "legacy" -> status == DraftListStatus.LEGACY_UNTRACKED;
            case "superseded" -> status == DraftListStatus.SUPERSEDED;
            case "blocked" -> !status.publishSuggestionAllowed(settings.strictApproval());
            default -> false;
        };
    }

    DraftReview approveDraft(String stagedFilename, DraftManifest.Actor reviewer) throws BookExportException {
        return approveDraft(stagedFilename, reviewer, null);
    }

    DraftReview requestChanges(String stagedFilename, DraftManifest.Actor reviewer) throws BookExportException {
        return requestChanges(stagedFilename, reviewer, null);
    }

    PublicationPlan publicationPreview(String filename, PublishCollisionMode mode) throws BookExportException {
        return publicationCoordinator.preview(settings, filename, mode);
    }

    PublishResult publish(String filename, PublishCollisionMode mode, DraftManifest.Actor actor)
            throws BookExportException {
        return publish(filename, mode, actor, null);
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
            DraftManifest.Actor reviewer,
            DraftVersion expected
    ) throws BookExportException {
        Path stagedPath = resolveStagedPath(stagedFilename);
        try {
            DraftReview review = manifestStore.approve(stagedPath, reviewer, expected);
            logReviewDecision(review, reviewer, "approved");
            return review;
        } catch (IOException exception) {
            throw manifestFailure("approve", stagedPath, exception);
        }
    }

    DraftReview requestChanges(
            String stagedFilename,
            DraftManifest.Actor reviewer,
            DraftVersion expected
    ) throws BookExportException {
        Path stagedPath = resolveStagedPath(stagedFilename);
        try {
            DraftReview review = manifestStore.requestChanges(stagedPath, reviewer, expected);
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
            DraftManifest.Actor actor,
            DraftVersion expected
    ) throws BookExportException {
        PublishResult result;
        try {
            result = publicationCoordinator.publish(
                    settings,
                    stagedFilename,
                    collisionMode,
                    actor,
                    expected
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
        if (exception instanceof DraftManifestStore.ReviewRejected) {
            return new BookExportException(safeMessage(exception), exception);
        }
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
