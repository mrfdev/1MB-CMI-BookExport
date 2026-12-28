package com.mrfloris.exportbook;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

/** Coordinates the durable reviewed-publication protocol as one cooperative writer. */
final class PublicationCoordinator {
    private final Clock clock;
    private final DraftManifestStore manifestStore;
    private final PublicationTransactionStore transactionStore;
    private final PublicationFaultInjector faultInjector;

    PublicationCoordinator(
            Clock clock,
            DraftManifestStore manifestStore,
            PublicationTransactionStore transactionStore
    ) {
        this(clock, manifestStore, transactionStore, PublicationFaultInjector.none());
    }

    PublicationCoordinator(
            Clock clock,
            DraftManifestStore manifestStore,
            PublicationTransactionStore transactionStore,
            PublicationFaultInjector faultInjector
    ) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.manifestStore = Objects.requireNonNull(manifestStore, "manifestStore");
        this.transactionStore = Objects.requireNonNull(transactionStore, "transactionStore");
        this.faultInjector = Objects.requireNonNull(faultInjector, "faultInjector");
    }

    synchronized PublishResult publish(
            ExportSettings settings,
            String stagedFilename,
            PublishCollisionMode collisionMode,
            DraftManifest.Actor publisher
    ) throws BookExportException {
        return publish(settings, stagedFilename, collisionMode, publisher, null);
    }

    synchronized PublishResult publish(
            ExportSettings settings,
            String stagedFilename,
            PublishCollisionMode collisionMode,
            DraftManifest.Actor publisher,
            DraftVersion expected
    ) throws BookExportException {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(collisionMode, "collisionMode");
        Objects.requireNonNull(publisher, "publisher");

        try {
            return PublicationWriteLock.withExclusiveLock(
                    settings.publishedDirectory(),
                    () -> publishWhileLocked(settings, stagedFilename, collisionMode, publisher, expected)
            );
        } catch (IOException exception) {
            throw new BookExportException(
                    "Unable to establish the cross-process publication lock; no publication "
                            + "transaction was started and no live file was changed.",
                    exception
            );
        }
    }

    /** Advisory only. Publication replans under the writer lock and checks the draft again. */
    synchronized PublicationPlan preview(
            ExportSettings settings, String stagedFilename, PublishCollisionMode collisionMode
    ) throws BookExportException {
        return preflight(settings, stagedFilename, collisionMode, null).plan();
    }

    private record Preflight(PublicationPlan plan, DraftVersion version) {
    }

    private Preflight preflight(
            ExportSettings settings,
            String stagedFilename,
            PublishCollisionMode collisionMode,
            DraftVersion expected
    ) throws BookExportException {
        DraftReview review;
        try {
            BookFileStore.requireWorkflowDirectory(settings.stagingDirectory());
            BookFileStore.requireWorkflowDirectory(settings.transactionDirectory());
            Path stagedPath = BookFileStore.resolveStagedFile(settings.stagingDirectory(), stagedFilename);
            review = manifestStore.inspectForPublication(stagedPath, settings.strictApproval(), expected);
        } catch (IOException exception) {
            throw reviewFailure(exception);
        }
        if (review.restored() && collisionMode != PublishCollisionMode.REPLACE_WITH_BACKUP) {
            throw new BookExportException("A restore must use replace to back up the original live file first.");
        }
        PublicationPlan plan;
        try {
            plan = BookFileStore.planPublication(
                    settings.stagingDirectory(),
                    settings.publishedDirectory(),
                    settings.archiveDirectory(),
                    settings.backupDirectory(),
                    stagedFilename,
                    collisionMode,
                    settings.maximumFilenameLength(),
                    clock,
                    UUID.randomUUID(),
                    review.actualFingerprint()
            );
        } catch (IOException exception) {
            throw new BookExportException(
                    "Unable to prepare the reviewed publication. No live file was changed.",
                    exception
            );
        }

        // The draft becomes its archive. Adding the live file or the preserved backup costs one text file.
        ExportLimits.checkStorage(settings, plan.expectedFingerprint().utf8Bytes());
        PublicationRecoveryReport recovery = recoveryReport(settings);
        if (recovery.hasGlobalBlocker()) {
            throw new BookExportException(
                    "Publication is blocked because the recovery journal contains unreadable records. "
                            + "A recovery auditor must inspect it first."
            );
        }
        // A legacy draft has no ID until adoption. Both filenames still block it.
        DraftVersion version = DraftVersion.from(review);
        if (recovery.entries().stream().anyMatch(entry -> entry.blocksPublication(
                version.draftId(),
                plan.stagedPath().getFileName().toString(),
                plan.publishedPath().getFileName().toString()
        ))) {
            throw new BookExportException(
                    "This draft or planned live filename has an unresolved publication transaction. "
                            + "Do not retry it until a recovery auditor reconciles the journal."
            );
        }
        return new Preflight(plan, version);
    }

    private PublishResult publishWhileLocked(
            ExportSettings settings,
            String stagedFilename,
            PublishCollisionMode collisionMode,
            DraftManifest.Actor publisher,
            DraftVersion expected
    ) throws BookExportException {
        Preflight checked = preflight(settings, stagedFilename, collisionMode, expected);
        PublicationPlan plan = checked.plan();
        DraftReview approved;
        try {
            approved = manifestStore.verifyOrAdoptBeforePublish(
                    plan.stagedPath(), publisher, settings.strictApproval(), checked.version()
            );
        } catch (IOException exception) {
            throw reviewFailure(exception);
        }

        String workflowRoots = PublicationTransaction.workflowRootsSha256(
                settings.stagingDirectory(),
                settings.publishedDirectory(),
                settings.archiveDirectory(),
                settings.backupDirectory(),
                settings.transactionDirectory()
        );
        PublicationTransaction transaction = PublicationTransaction.prepared(
                plan.transactionId(),
                clock.instant(),
                approved.manifest(),
                publisher,
                collisionMode,
                plan.publishedPath().getFileName().toString(),
                plan.archivePath().getFileName().toString(),
                filename(plan.backupPath()),
                plan.originalPublishedFingerprint(),
                workflowRoots
        );
        try {
            transaction = transactionStore.create(transaction);
            faultInjector.check(PublicationBoundary.PREPARED_DURABLE);
        } catch (IOException exception) {
            throw new BookExportException(
                    "Unable to durably prepare publication; no backup or live mutation was authorized.",
                    exception
            );
        }

        if (plan.replacesPublishedFile()) {
            try {
                BookFileStore.createReplacementBackup(plan);
                faultInjector.check(PublicationBoundary.BACKUP_FILE_COMMITTED);
                transaction = transactionStore.update(
                        transaction,
                        PublicationTransactionState.BACKUP_CREATED
                );
                faultInjector.check(PublicationBoundary.BACKUP_CREATED_DURABLE);
            } catch (IOException | BookExportException exception) {
                throw unresolvedBeforeLive(exception);
            }
        }

        PublishResult result = null;
        try {
            result = BookFileStore.commitLive(plan);
            faultInjector.check(PublicationBoundary.LIVE_FILE_COMMITTED);
        } catch (IOException | BookExportException exception) {
            if (result != null) {
                return result.withManifest(null, liveWarning());
            }
            throw new BookExportException(
                    "Publication stopped with an unresolved transaction. The live outcome may be uncertain; "
                            + "do not retry before recovery review.",
                    exception
            );
        }

        try {
            transaction = transactionStore.update(
                    transaction,
                    PublicationTransactionState.LIVE_COMMITTED
            );
            faultInjector.check(PublicationBoundary.LIVE_COMMITTED_DURABLE);
        } catch (IOException exception) {
            return result.withManifest(null, liveWarning());
        }

        DraftManifest pendingManifest;
        try {
            pendingManifest = manifestStore.checkpointCommittedPublication(
                    result.stagedPath(),
                    approved.manifest(),
                    result.publishedPath(),
                    result.backupPath(),
                    result.backupFingerprint(),
                    collisionMode,
                    publisher
            );
            faultInjector.check(PublicationBoundary.MANIFEST_CHECKPOINT_COMMITTED);
        } catch (IOException exception) {
            return result.withManifest(null, liveWarning());
        }
        result = result.withManifest(pendingManifest, null);

        try {
            transaction = transactionStore.update(
                    transaction,
                    PublicationTransactionState.MANIFEST_CHECKPOINTED
            );
            faultInjector.check(PublicationBoundary.MANIFEST_CHECKPOINTED_DURABLE);
        } catch (IOException exception) {
            return result.withManifest(pendingManifest, journalWarning("manifest checkpoint"));
        }

        Path archivedPath = null;
        try {
            archivedPath = BookFileStore.createArchive(plan);
            faultInjector.check(PublicationBoundary.ARCHIVE_FILE_COMMITTED);
        } catch (IOException | BookExportException exception) {
            String warning = archivedPath == null
                    ? "Publication is live and checkpointed, but archival is incomplete. "
                    : "The archive exists, but its transaction checkpoint is incomplete. ";
            return result.withArchiveOutcome(archivedPath, warning
                    + "The staged source was not deliberately removed; do not retry publication.");
        }
        result = result.withArchiveOutcome(archivedPath, null);

        try {
            transaction = transactionStore.update(
                    transaction,
                    PublicationTransactionState.ARCHIVE_CREATED
            );
            faultInjector.check(PublicationBoundary.ARCHIVE_CREATED_DURABLE);
        } catch (IOException exception) {
            return result.withArchiveOutcome(
                    archivedPath,
                    journalWarning("archive creation")
            );
        }

        try {
            BookFileStore.removeStagedAfterArchive(plan);
            faultInjector.check(PublicationBoundary.STAGED_FILE_REMOVED);
        } catch (IOException | BookExportException exception) {
            return result.withArchiveOutcome(
                    archivedPath,
                    "The live file and archive exist, but staged-source cleanup is incomplete or uncertain. "
                            + "Do not retry publication; inspect recovery status."
            );
        }

        try {
            transaction = transactionStore.update(
                    transaction,
                    PublicationTransactionState.STAGED_REMOVED
            );
            faultInjector.check(PublicationBoundary.STAGED_REMOVED_DURABLE);
        } catch (IOException exception) {
            return result.withManifest(
                    pendingManifest,
                    journalWarning("staged-source cleanup")
            );
        }

        DraftManifest finalizedManifest;
        try {
            finalizedManifest = manifestStore.finalizePublication(
                    plan.stagedPath(),
                    plan.publishedPath(),
                    plan.archivePath(),
                    plan.backupPath(),
                    plan.originalPublishedFingerprint(),
                    collisionMode,
                    publisher,
                    faultInjector
            );
            faultInjector.check(PublicationBoundary.MANIFEST_FINALIZED);
        } catch (IOException exception) {
            return result.withManifest(
                    pendingManifest,
                    "The live file and archive exist, but manifest finalization is incomplete or uncertain. "
                            + "Do not retry publication; inspect recovery status."
            );
        }
        result = result.withManifest(finalizedManifest, null);

        try {
            transaction = transactionStore.update(
                    transaction,
                    PublicationTransactionState.FINALIZED
            );
            faultInjector.check(PublicationBoundary.FINALIZED_DURABLE);
        } catch (IOException exception) {
            return result.withManifest(
                    finalizedManifest,
                    journalWarning("manifest finalization")
            );
        }

        try {
            transactionStore.delete(transaction);
            faultInjector.check(PublicationBoundary.JOURNAL_DELETED);
        } catch (IOException exception) {
            return result.withManifest(
                    finalizedManifest,
                    "Publication is fully finalized, but its completed transaction journal remains. "
                            + "Read-only recovery inspection can verify the residual record."
            );
        }
        return result;
    }

    PublicationRecoveryReport recoveryReport(ExportSettings settings) {
        return new PublicationRecoveryScanner(settings, transactionStore, clock).scan();
    }

    private static BookExportException reviewFailure(IOException exception) {
        String message = exception instanceof DraftManifestStore.ReviewRejected
                ? exception.getMessage()
                : "Unable to verify the draft or workflow directories. Check the server log.";
        return new BookExportException(message, exception);
    }

    private static BookExportException unresolvedBeforeLive(Exception cause) {
        return new BookExportException(
                "Publication stopped before the live commit, but a durable transaction remains for "
                        + "backup/checksum review. Do not retry it yet.",
                cause
        );
    }

    private static String liveWarning() {
        return "The live file was committed, but the durable publication workflow is incomplete. "
                + "Do not publish this draft again; inspect read-only recovery status.";
    }

    private static String journalWarning(String completedPhase) {
        return "The " + completedPhase + " completed, but its journal state could not be advanced. "
                + "Do not retry publication; inspect read-only recovery status.";
    }

    private static String filename(Path path) {
        return path == null ? null : path.getFileName().toString();
    }
}
