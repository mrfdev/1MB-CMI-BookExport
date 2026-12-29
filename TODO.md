# BookExport roadmap

The next-version worktree combines the planned maintenance, author and publishing releases in 2.2.0. Checked items describe implemented behavior. See the [verification records](docs/verification/) for what ran on each build.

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

Keep the live server untouched throughout. Retain a complete matching snapshot of the old workflow for rollback.

- [ ] Commit the existing build 025 work on `master` before merging. Recheck the working tree against `maintenance/2.0.3` and reuse its commit (`a028ae8`) if it still matches. Preserve any newer edits separately.
- [ ] Merge `next-version` into `master`. Verify the merged tree against the tested build 026 source and [release record](docs/verification/build-026.md).
- [ ] Push `master`, `next-version` and `maintenance/2.0.3` to GitHub and verify each remote branch matches its local commit. Keep the maintenance branch available for 2.0.3 fixes.

## Remaining checks and follow-up

- [ ] Complete the [manual checklist](checklist-bookexport.md) with graphical Java and Bedrock clients, including clipboard, hover and accessibility checks. Protocol clients cannot verify visual layout.
- [ ] Decide which optional policies to enable for the actual server and agree on a retention policy for superseded drafts. Never automatically delete recovery evidence.
- [ ] Review the [remaining backlog](feature-improvements-bookexport.md) for additional renderers, translations, storage management and test infrastructure.
