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
        Map<FileScope, String> directories = new EnumMap<>(FileScope.class);
        for (FileScope scope : FileScope.values()) {
            Path directory = scope.directory(settings);
            String count;
            try {
                count = Integer.toString(exporter.listFiles(scope).size());
            } catch (BookExportException exception) {
                count = "unavailable";
            }
            directories.put(scope, describe(directory, count + " .txt file(s)"));
        }

        PublicationRecoveryReport report = exporter.recoveryReport();
        String transactions = describe(settings.transactionDirectory(), report.entries().size() + " journal record(s)");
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

    private static String describe(Path directory, String summary) {
        return directory + " (" + (writable(directory) ? "writable" : "not writable") + ", " + summary + ')';
    }
}
