# BookExport changelog

## BookExport 2.3.0 build 036 · 2026-12-29

- Preview, stage or export an offhand book explicitly. See possible name conflicts when allowed to list published files.
- Add plain text, Markdown, component-based MiniMessage, optional private JSON, CMI page labels and literal-tag escaping.
- Filter published history by author UUID, UTC date and outcome. Delegate diagnostic sections and restrict player-authored markup separately.
- Preview a discard or age-based prune. Confirm the exact selection within two minutes to move verified files into private retained storage. No automatic cleanup runs.
- Keep CMI refresh off by default. A separate permission and setting allow a fixed full reload request after completed CMI publication.
- Extend Dutch diagnostics, add a reviewed sample configuration, synthetic books and an offline Paper smoke runner.
- Preserve whitespace around Markdown emphasis and keep typed MiniMessage actions literal. Distinguish generated labels from authored warnings and include source checksums in retention receipts.
- Verify Paper API `26.4.1.build.91-beta` on Paper 26.4.1 BETA build 91 and compatibility build 90. See [local verification](docs/verification/build-036.md).

## BookExport 2.2.0 build 026 · 2026-12-28 <!-- release-metadata-history -->

- Preview staging, find personal drafts by UUID and submit new revisions while preserving prior decisions. Copy the actual filename from the receipt.
- Add a staging-only permission, help topics, a filtered inbox, revision comparisons and advisory markup counts. Show full history and recovery IDs in console.
- Bind suggested decisions to the displayed revision. Check publication blockers before adopting legacy files or recording implicit approval. Keep syntax hints out of clickable titles.
- Preview publication names and backups. Restore verified historical bytes through a separate review and explicit backed-up replacement.
- Check candidate configuration without writing files. Configure strict approvals, strict command parsing, limits and English or Dutch author labels. Existing version 3 configurations keep compatible defaults.
- Compile against Paper API `26.4.1.build.91-beta` and verify on Paper 26.4.1 BETA build 91 and compatibility build 90. See the [verification record](docs/verification/build-026.md) and [rollback requirements](docs/installation.md#rollback).

## BookExport 2.0.3 build 025 · 2026-12-27 <!-- release-metadata-history -->

- Target Paper 26.4.1 BETA build 91 with `26.4.1.build.91-beta`. Use the same artifact on compatibility build 90.
- Register `/bookexport` and `/bexport` through Paper BasicCommand. Preserve permission defaults, legacy aliases, scoped completion, custom titles and the independent replacement grant.
- Capture the held book and actor on the server thread. Run configuration reads, rendering, storage, hashing, history and recovery on one bounded worker. Recheck session, configuration and permissions before queued work and replies.
- Reserve space for UTF-8 companion names, collision counters and the archive transaction UUID. Keep existing text, manifests, journal schemas and configuration versions intact.
- Distinguish review refusals from storage errors. Offer CMI reload advice only after a completed publication with CMI enabled.
- Pin Gradle 9.9.4 and JUnit 6.1.3 and verify dependency checksums strictly. Compile with installed Oracle JDK 25 for Java 25 bytecode. Run tests and Paper with Oracle JDK 27.
- Advance the build number before each plugin compile, including failed attempts. Verify retained release JARs without recompiling.

The [verification record](docs/verification/build-025.md) includes the artifact hashes, attempt history and local test results. See [installation and rollback](docs/installation.md#rollback) before any authorized server work. <!-- release-metadata-history -->

## Previous releases

- [Build 021](docs/verification/build-021.md) covered the previous Paper target. <!-- release-metadata-history -->
- [Build 020](docs/verification/build-020.md) and [build 019](docs/verification/build-019.md) retain earlier evidence. <!-- release-metadata-history -->
