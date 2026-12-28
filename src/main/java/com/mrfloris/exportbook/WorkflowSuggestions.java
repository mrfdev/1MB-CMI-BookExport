package com.mrfloris.exportbook;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Advisory names only. Every operation still resolves and validates its inputs on disk. */
record WorkflowSuggestions(List<String> staged, List<String> history, List<String> recovery) {
    static final WorkflowSuggestions EMPTY = new WorkflowSuggestions(List.of(), List.of(), List.of());

    WorkflowSuggestions {
        staged = List.copyOf(staged);
        history = List.copyOf(history);
        recovery = List.copyOf(recovery);
    }

    static WorkflowSuggestions read(BookExporter exporter, PublicationRecoveryReport report) {
        List<String> staged;
        try {
            staged = exporter.listFiles(FileScope.STAGED);
        } catch (BookExportException exception) {
            staged = List.of();
        }
        List<String> history;
        try {
            history = exporter.manifestHistory().stream().map(DraftManifest::draftId).map(UUID::toString).toList();
        } catch (BookExportException exception) {
            history = List.of();
        }
        List<String> recovery = report.entries().stream().map(PublicationRecoveryEntry::transactionId)
                .filter(Objects::nonNull).map(UUID::toString).distinct().toList();
        return new WorkflowSuggestions(staged, history, recovery);
    }
}
