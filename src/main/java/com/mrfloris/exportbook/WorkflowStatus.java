package com.mrfloris.exportbook;

import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

/** One off-thread inspection shared by status and workflow diagnostics. */
record WorkflowStatus(
        Map<FileScope, String> directories,
        String transactions,
        ManifestHealth manifests,
        String manifestError,
        PublicationRecoveryReport recovery
) {
    static WorkflowStatus inspect(BookExporter exporter) {
        ExportSettings settings = exporter.settings();
        boolean dutch = settings.policy().dutch();
        Map<FileScope, String> directories = new EnumMap<>(FileScope.class);
        for (FileScope scope : FileScope.values()) {
            Path directory = scope.directory(settings);
            String count;
            try {
                count = Integer.toString(exporter.listFiles(scope).size());
            } catch (BookExportException exception) {
                count = dutch ? "onbekend" : "unavailable";
            }
            directories.put(scope, describe(directory, count + (dutch ? " .txt-bestand(en)" : " .txt file(s)"), dutch));
        }

        PublicationRecoveryReport report = exporter.recoveryReport();
        String transactions = describe(settings.transactionDirectory(), report.entries().size()
                + (dutch ? " logboekmelding(en)" : " journal record(s)"), dutch);
        ManifestHealth health = null;
        String error = null;
        try {
            health = exporter.manifestHealth();
        } catch (BookExportException exception) {
            error = exception.getMessage();
        }
        return new WorkflowStatus(Map.copyOf(directories), transactions, health, error, report);
    }

    static boolean writable(Path directory) {
        return Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS) && Files.isWritable(directory);
    }

    private static String describe(Path directory, String summary, boolean dutch) {
        String mode = writable(directory) ? (dutch ? "beschrijfbaar" : "writable")
                : (dutch ? "niet beschrijfbaar" : "not writable");
        return directory + " (" + mode + ", " + summary + ')';
    }
}
