package com.mrfloris.exportbook;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Immutable relationship between two independently reviewed drafts. */
record DraftRevision(UUID previous, UUID current, int pagesDelta, int unitsDelta, long bytesDelta, Instant createdAt) {
    DraftRevision {
        Objects.requireNonNull(previous);
        Objects.requireNonNull(current);
        Objects.requireNonNull(createdAt);
        if (previous.equals(current)) {
            throw new IllegalArgumentException("A revision cannot point to itself.");
        }
    }

    static DraftRevision between(DraftManifest source, UUID next, ExportPreview preview) {
        return new DraftRevision(source.draftId(), next,
                preview.book().pageCount() - source.sourcePages(),
                preview.book().utf16Units() - source.sourceUtf16Units(),
                preview.utf8Bytes() - source.effectiveFingerprint().utf8Bytes(), preview.createdAt());
    }
}
