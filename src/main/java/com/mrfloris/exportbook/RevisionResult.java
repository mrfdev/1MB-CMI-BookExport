package com.mrfloris.exportbook;

/** The new staged draft and the content-free change summary for its predecessor. */
record RevisionResult(ExportResult export, DraftRevision revision) {
}
