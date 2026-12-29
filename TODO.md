# BookExport roadmap

BookExport 2.2.0 combines the planned maintenance, author and publishing releases on `master`. See the [verification records](docs/verification/) for what ran on each build.

## Maintenance and usability

- [x] Check collisions, recovery, storage and review policy before recording implicit approval or adopting a legacy file.
- [x] Distinguish implicit and explicit decisions. Bind chat actions to draft identity, manifest revision and checksum. Detect stale manually typed decisions after review.
- [x] Keep syntax placeholders out of suggested commands and respect custom title access.
- [x] Show the actual copyable staging filename, a private status link and compact checksum details.
- [x] Show full IDs to console history and recovery users.
- [x] Add regression coverage for click actions, permissions, collisions, tampering, filename reuse and stale decisions.

## Authors and reviewers

- [x] Add a staging preview and a staging-only grant, including on direct-mode servers.
- [x] List personal drafts by server UUID. Preserve prior drafts and decisions on revision.
- [x] Keep revision history with changes in pages, units and bytes without logging text.
- [x] Add help topics, a filtered staff inbox, and advisory counts for directives, interactive tags and placeholders.
- [x] Add configurable author messages with English and Dutch labels.
- [x] Add optional strict command parsing, per-player cooldowns, file counts and byte limits.

## Publication and administration

- [x] Preview publication names, conflicts and proposed backups without changing the workflow.
- [x] Allow explicit approval to be required for every staged publication.
- [x] Validate configuration without installing it or creating workflow directories.
- [x] Stage verified history from archives or backups, then require explicit approval and backed-up replacement.
- [x] Cover failure paths, unknown owners, incomplete revisions, corrupt sources and recovery blocks with automated tests.

## Verification

- [x] Run 344 automated tests on Oracle JDK 27, including both case-sensitive checks.
- [x] Verify the same build 026 artifact on Paper 26.4.1 builds 90 and 91. All 14 scenarios passed, including upgrades and clean restarts. See [the report](docs/verification/build-026.md).

## Merge and push to GitHub

The merge did not change the live server. Retain a complete matching snapshot of the old workflow for rollback.

- [x] Preserve build 025 on `master` using `a028ae8` after confirming all 122 files matched the saved maintenance commit.
- [x] Merge `next-version` into `master` in `7f6636b`. The merged source and resources matched the build 026 sources JAR. All three JARs passed the [release checks](docs/verification/build-026.md).
- [x] Push `master`, `next-version` and `maintenance/2.0.3` to GitHub and verify all three remote commits. Keep `maintenance/2.0.3` available for 2.0.3 fixes.

## Remaining checks and follow-up

- [ ] Complete the [manual checklist](checklist-bookexport.md) with graphical Java and Bedrock clients, including clipboard, hover and accessibility checks. Protocol clients cannot verify visual layout.
- [ ] Decide which optional policies to enable for the actual server and agree on a retention policy for superseded drafts. Never automatically delete recovery evidence.
- [ ] Review the [remaining backlog](feature-improvements-bookexport.md) for additional renderers, translations, storage management and test infrastructure.
