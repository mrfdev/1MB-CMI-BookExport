package com.mrfloris.exportbook;

import java.io.IOException;
import java.nio.file.Path;

/** Re-enters the staged review workflow without touching live files or replaying an old transaction. */
final class DraftRestore {
    private DraftRestore() {
    }

    static ExportResult stage(
            BookExporter exporter, FileScope scope, String filename, DraftManifest.Actor actor
    ) throws BookExportException {
        ExportSettings settings = exporter.settings();
        DraftManifestStore manifests = exporter.manifestStore();
        try {
            BookFileStore.requireWorkflowDirectory(settings.transactionDirectory());
            RestoreSource source = manifests.restoreSource(settings, scope, filename);
            String target = source.publishedFilename();
            if (exporter.recoveryReport().blocksPublication(source.draftId(), target, target)) {
                throw new BookExportException(
                        "A recovery journal blocks this restore. Inspect recovery before continuing."
                );
            }
            if (source.fingerprint().utf8Bytes() > Integer.MAX_VALUE) {
                throw new BookExportException("This file exceeds the supported export size.");
            }
            int bytes = Math.toIntExact(source.fingerprint().utf8Bytes());
            exporter.enforceLimits(actor.uuid(), bytes);
            Path staged = BookFileStore.stageRestore(settings, source);
            DraftManifest manifest = manifests.createRestored(staged, source, actor);
            exporter.recordExport(actor.uuid());
            return new ExportResult(staged, FileScope.STAGED, manifest.sourcePages(), manifest.sourceUtf16Units(),
                    bytes, manifest.draftId(), source.fingerprint().sha256());
        } catch (IOException exception) {
            throw new BookExportException(
                    "Could not verify or stage this restore. Inspect history and staging before retrying.", exception
            );
        }
    }
}
