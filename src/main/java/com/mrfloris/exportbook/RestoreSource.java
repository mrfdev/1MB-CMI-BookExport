package com.mrfloris.exportbook;

import java.nio.file.Path;
import java.util.UUID;

/** Source verified against a finalized publication. Verify the copied bytes again before use. */
record RestoreSource(Path path, String publishedFilename, ContentFingerprint fingerprint, UUID draftId) {
    @Override
    public String toString() {
        return "RestoreSource[filename=" + path.getFileName() + ", draftId=" + draftId + ']';
    }
}
