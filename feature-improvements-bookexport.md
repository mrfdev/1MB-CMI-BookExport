# BookExport Feature Improvements and Hardening Backlog

This document separates completed 2.0 modernization work from proposed follow-up work. It is intentionally a backlog, not a claim that every idea belongs in the plugin.

## Authoring and review improvements

See the [delivery checklist](TODO.md) and [command reference](docs/commands.md) for staging-only author access, personal drafts, revision lineage, the staff inbox, version-aware confirmations, console UUIDs, publication preview and verified restores. The beta priorities below distinguish local checks from approvals and client observations still required.

## Completed for the 2.0.3 compatibility cycle <!-- release-metadata-history -->

- [x] Compile against Paper 26.4.1 beta build 91 and verify the same plugin bytes on the compatibility build 90.
- [x] Migrate both command names to Paper BasicCommand and preserve per-action permission checks.
- [x] Move workflow I/O off the server thread and revalidate queued requests before execution and delivery.
- [x] Reserve UTF-8 space for companion files, collision suffixes and archive transaction IDs.
- [x] Keep CMI reload advice conditional on the integration and a completed publication.
- [x] Verify dependency checksums, reserve build numbers before compilation and verify release bytes independently.
- [x] Exercise standalone and integrated servers on both target builds with a protocol client, synthetic books, UUID-based LuckPerms grants, explicit denials and a restart comparison.
- [x] Run both case-variant manifest tests on a case-sensitive filesystem and cover queue saturation, shutdown interruption and suppressed replies.

## Completed for the 2.0.2 compatibility cycle <!-- release-metadata-history -->

- [x] Target Java 25 and the exact stable Paper API `26.2.build.84-stable`. <!-- release-metadata-history -->
- [x] Test runtime compatibility with installed Oracle Java 25.0.4.1 and 26.0.2.1. <!-- release-metadata-history -->
- [x] Remove deprecated Bungee chat, `ChatColor`, and written-book string APIs.
- [x] Read written-book Adventure components and writable-book strings through the correct material-specific APIs.
- [x] Remove the blanket deprecation suppression and treat all compiler warnings as errors.
- [x] Correct CMI pagination so `<NextPage>` appears only between source pages.
- [x] Own CMI's first directive line with `<AutoPage>`.
- [x] Preserve PAPI/CMI-looking tokens instead of resolving them as the exporter.
- [x] Add validated color conversion with decoration and reset preservation.
- [x] Add Unicode-aware, bounded, traversal-safe filenames.
- [x] Check filename collisions case-insensitively and write complete content through temporary files.
- [x] Add config version 3 with a staged-by-default workflow and an explicit direct mode.
- [x] Preserve version 2 configs in direct compatibility mode without rewriting configs or moving files.
- [x] Add `/bookexport stage [title]`, which always stages regardless of workflow mode.
- [x] Add explicit reviewed-draft publication with `fail`, `unique`, and `replace-with-backup` collision modes.
- [x] Require independent `bookexport.admin.publish` and non-inherited `bookexport.admin.replace` permissions.
- [x] Create a timestamped backup before every replacement, checkpoint each live commit, and archive every normally completed publication while retaining a pending audit state on warning.
- [x] Reject traversal, symbolic links, non-regular candidates, overlapping workflow directories, and ambiguous case-insensitive publication matches.
- [x] Add scoped published/staged/archive/backup listing with clickable Previous/Next player controls.
- [x] Preserve the selected list scope during navigation, copy filenames on click, and make Publish a suggested explicit-`fail` command rather than an immediate action.
- [x] Add validated immutable settings and safe reload rollback.
- [x] Add granular `bookexport.*` permissions and legacy aliases.
- [x] Add `info`, `help`, `admin`, and `debug` command families.
- [x] Add content-free held-book diagnostics and export preview.
- [x] Generate version and target metadata from Gradle instead of hard-coding Java constants.
- [x] Add JUnit regression tests for filenames, colors, resets, malformed sequences, and CMI pagination.
- [x] Add storage tests for collision modes, exact-byte backups/archives, draft preservation, traversal, and symbolic links.
- [x] Add pure list/publish argument parser tests and Adventure action tests for navigation, clipboard names, and suggested publication.
- [x] Create atomic `<draft>.bookexport-manifest.properties` sidecars for managed staged drafts without changing config version 3.
- [x] Record stable manifest ID, origin, intended/actual filename, stager identity, book author, UTC creation time, page/unit/byte counts, and initial SHA-256 without storing page content.
- [x] Record review status, actor, UTC time, and checksum plus publisher, mode, final filename/checksum, archive, backup, and publication outcome.
- [x] Add content-free `review`, `approve`, `changes`, paginated `history`, and `history show <id>` administration commands.
- [x] Add independent review, approval, and history permissions to the non-replacing master while keeping replacement separate.
- [x] Show staged review state with confirmation-oriented Review, Approve, Changes, and Publish actions.
- [x] Keep explicit approval recommended and backward compatible: unchanged unreviewed and legacy drafts can publish with implicit publisher approval.
- [x] Detect changed or corrupt managed drafts and fail closed until the current bytes are approved or the manifest is repaired.
- [x] Preserve exact approved/published SHA-256 values so staff can prove the live bytes match the reviewed draft.
- [x] Keep manifest sidecars out of CMI and keep both manifests and audit logging free of page content.
- [x] Claim a content-free creation marker before exposing native staged text, reject incomplete pairs, and resolve manifest companions case-insensitively.
- [x] Checkpoint a committed live publication before archive/delete work so warnings cannot invite accidental republishing.
- [x] Keep valid publication history available when an unrelated active sidecar is malformed or case-ambiguous, while direct operations on that draft still fail closed.
- [x] Add a strict, content-free publication write-ahead journal under the fixed internal `transactions/` directory without changing config version 3.
- [x] Precompute exact live, archive, and optional replacement-backup filenames before mutation, with the complete transaction UUID in both history filenames.
- [x] Split publication into durable `prepared`, `backup-created`, `live-committed`, `manifest-checkpointed`, `archive-created`, `staged-removed`, and `finalized` boundaries.
- [x] Atomically store and revision-check transaction metadata, flush file and directory state, reject corrupt/ambiguous/symbolic-linked journals, and fail closed on exact-target races.
- [x] Add read-only startup checksum reconciliation with explicit abandoned, interrupted, residual-complete, conflict, and unreadable assessments.
- [x] Block an affected draft/staged/live name while its readable transaction is unresolved and block globally when an unreadable journal has no trustworthy scope.
- [x] Add `/bookexport admin recovery list|show` plus independent `bookexport.admin.recovery`, while keeping ordinary status/startup output aggregate-only.
- [x] Prohibit automatic journal replay, rollback, retry, republish, deletion, archive completion, manifest promotion, cleanup, and CMI reload.
- [x] Add fault-injection/reconciliation coverage for every publication boundary, every collision mode, restart-idempotent scans, checksum truth combinations, workflow-root drift, and residual journals.
- [x] Add sentinel privacy tests proving malformed journal input, scanner findings, exceptions, and object text do not leak book content or absolute workflow paths.
- [x] Pass the build 017 release gate with 165 tests (163 passed and two filesystem-specific skips), Java class-file major version 69, and a Paper 26.2 build 60 console smoke test; retain it as the pre-journal baseline. <!-- release-metadata-history -->
- [x] Pass the build 018 gate with 250 tests (248 passed and two filesystem-specific skips), SHA-256 `8dc385aeebecef356b6939c088e5e9a4daeb4cfeead7bd0797007ca20cfefe25`, Java class-file major version 69, the expanded descriptor, and a clean Paper 26.2 build 60 console smoke test. <!-- release-metadata-history -->
- [x] Pass the build 019 release gate with 253 tests (251 passed and two filesystem-specific skips), SHA-256 `b2c55799ba63e7c7885eb568ff38e0a4d375f697857cb16fdd1e5ec3a26825f5`, Java class-file major version 69, the exact stable Paper API, generated release metadata, command aliases, and build-breaking artifact/documentation drift checks. <!-- release-metadata-history -->
- [x] Pass the build 020 release gate with JDK 25.0.4.1, complete JUnit suites on Java 25.0.4.1 and 26.0.2.1 (253 tests each, 251 passed and two filesystem-specific skips), and SHA-256 `b7f8ac362d80332dfe1369361d9a82f9c9ef3af967a9f94596304071d8cfc38f`; the canonical full rebuild, metadata gate, both Paper smoke suites, and clean restarts passed. <!-- release-metadata-history -->
- [x] Rewrite the README and create an in-game beta checklist.

- [x] Retain the [BookExport 2.0.2 build 021 verification](docs/verification/build-021.md) for Paper 26.3. <!-- release-metadata-history -->

## Current verification

Current BookExport 2.3.0 verification uses build 036, Paper API `26.4.1.build.91-beta`,
Oracle JDK 25.0.5.1 for compilation and Oracle JDK 27.0.1.1 for automated tests
and smoke validation. Main JAR SHA-256: `8eba1157b0dc8693c23c8dfca592ca1890031e92a075def05ef3732ef4ed76d5`.
See [build verification](docs/verification/build-036.md).

## Beta priorities

### P0: validate before production use

- [ ] Complete every item in `checklist-bookexport.md` with at least one OP and one restricted tester.
- [x] Provide [ten repeatable book fixtures](docs/local-testing.md#synthetic-books) and test them on both Paper builds.
- [x] Recommend separate markup grants, literal tag escaping and explicit review in the [local profile](examples/reviewed.yml).
- [x] Choose `fail` as the default. Verify deliberate `unique` and permission-gated, backed-up `replace` on local CMI copies. Rollout remains separate.
- [x] Smoke-test CMI 9.8.8.5 and CMILib 1.5.9.9 startup stability on Paper 26.2 stable build 84 under Java 25.0.4 and 26.0.2; in-game behavior remains covered by the beta checklist. <!-- release-metadata-history -->
- [x] Reverify CMI 9.8.9.9 and CMILib 1.5.9.9 with build 020 on Oracle Java 25.0.4.1 and 26.0.2.1, including publication, backup, restart, and shutdown checks; player/client behavior remains covered by the beta checklist. <!-- release-metadata-history -->

### P1: publishing workflow follow-ups

- [x] Optionally run a narrowly configured CMI refresh command after publish; keep it disabled by default.
- [x] Add a durable transaction journal and read-only startup recovery report for a process or host crash between backup, publication, manifest update, archive, staged cleanup, and finalization steps.
- [x] Add a non-blocking cooperative cross-process lock for direct and reviewed publication, while retaining the explicit single-owner policy for separate Paper installations and external tools that do not honor advisory locks.
- [x] Add a content-aware review report that flags CMI directives, interactive tags, and placeholder tokens without logging raw page content.
- [x] Consider an opt-in strict policy that requires explicit approval for every managed and legacy draft; keep the current non-blocking compatibility policy until deliberately configured.
- [x] Add `/bookexport admin discard <staged-file>` with a separate permission and confirmation-oriented UI.
- [x] Add safe restore commands for selected archives or backups; require the same independent replacement permission and create another backup.
- [x] Add configurable retention and explicit prune commands for archives/backups; never prune silently by default.
- [x] Add configurable retention and explicit prune commands for completed manifest history; never prune review records silently by default.

### P1: resource and abuse controls

- [x] Add per-player export cooldowns.
- [x] Add maximum generated bytes per export.
- [x] Add maximum file count or disk quota.
- [x] Snapshot Bukkit item data on the main thread and move slow external-path file I/O to a safe asynchronous worker.

### P1: command and permission flexibility

- [x] Add English and Dutch author labels with configurable overrides.
- [x] Extend Dutch staff diagnostics, command validation, review and recovery errors. Preserve identifiers and use an English fallback for technical details.
- [x] Add `/bookexport help <command>` detail pages.
- [x] Add `/bookexport admin validate` to validate configuration and destination without applying changes.
- [x] Add optional player, time, and outcome filters to the existing manifest-history command.
- [x] Check runtime, held-book, CMI, workflow and preview debug permissions independently.
- [x] Add a strict/deprecation mode that rejects unknown subcommands instead of treating every unknown word as a legacy title.
- [x] Gate author tags and images with `bookexport.export.cmi-markup` when restrictions are enabled.
- [x] Gate placeholder syntax separately with `bookexport.export.placeholder-markup`.

## Fidelity improvements

- [x] Add an optional JSON sidecar that preserves full Adventure components, including click and hover events.
- [x] Add a Markdown renderer.
- [x] Make the MiniMessage renderer component-aware rather than converting legacy codes after serialization.
- [x] Add a strict plain-text renderer using Adventure's plain serializer.
- [x] Review experimental raw and filtered alternatives on both API builds. Keep the stable component path and [document the privacy limit](docs/operations.md#private-components).
- [x] Add configurable treatment for empty pages and trailing blank lines.
- [x] Add a configurable escape strategy for literal CMI reserved lines such as `<NextPage>`.
- [x] Consider offhand selection only as an explicit command option; keep main hand as the unambiguous default.

## CMI-specific improvements

- [x] Support controlled first-line directives such as `<AutoAlias>`, `<Hidden>`, and `<ReqPermission>` through validated configuration.
- [x] Support safe page labels after generated page breaks.
- [x] Warn of matching published names in author preview only for senders allowed to list those names.
- [x] Provide a CMI preview that flags reserved directives and interactive tags without displaying sensitive page content in console logs.
- [x] Add an integration test fixture based on the official CMI CustomText grammar.
- [x] Document the [full CMI refresh](docs/integrations.md#cmi-refresh) available on the tested version. Verify page two and its viewer placeholder independently. Recheck scope on CMI updates.

## Permission review

The current model deliberately keeps publishing power trusted by default.

| Capability | Current node | Review note |
| --- | --- | --- |
| Stage without direct export | `bookexport.stage` | Suitable for trusted reviewers who also author drafts |
| Export signed book | `bookexport.export` | Appropriate as a trusted-author node |
| Choose filename/title | `bookexport.export.custom-title` | Correctly separated from base export |
| Public version info | `bookexport.info` | Safe for everyone |
| Permission-filtered help | `bookexport.help` | Safe for everyone |
| Filesystem/config status | `bookexport.admin.status` | Keep trusted; exposes destination path |
| List filenames | `bookexport.admin.list` | Keep trusted if filenames contain private titles |
| List staged drafts | `bookexport.admin.list.staged` | Keep separate; draft titles and publish suggestions are review data |
| List archives | `bookexport.admin.list.archive` | Keep trusted; exposes historical titles |
| List replacement backups | `bookexport.admin.list.backups` | Keep trusted; exposes historical live names |
| Review manifest integrity | `bookexport.admin.review` | Keep trusted; exposes stager, author, filename, timestamps, and checksums but never page content |
| Approve/request changes | `bookexport.admin.approve` | Included by `bookexport.admin`; records a review decision bound to exact current bytes |
| View manifest history | `bookexport.admin.history` | Keep trusted; exposes content-free review and publication audit metadata |
| Inspect recovery journal | `bookexport.admin.recovery` | Keep trusted; read-only, but exposes transaction IDs, publisher identity, basename filenames, timestamps, states, and checksums |
| Reload config | `bookexport.admin.reload` | Keep trusted |
| Runtime/book diagnostics | `bookexport.admin.debug` | Keep trusted; content is intentionally omitted |
| Publish staged CMI text | `bookexport.admin.publish` | Included by `bookexport.admin`; permits `fail` and `unique`, not replacement by itself |
| Replace existing file | `bookexport.admin.replace` | Independent, default false, and deliberately excluded from current and legacy master nodes |
| Author CMI tags or placeholders | `bookexport.export.cmi-markup` and `bookexport.export.placeholder-markup` | Checked separately with `restrict-markup` enabled |
| Retain a draft or finalized history bundle | `bookexport.admin.discard` or `bookexport.admin.prune` | Independent grants with two-minute confirmations |
| Request a full CMI refresh | `bookexport.admin.refresh` | Separate grant and configuration switch required |

Avoid manual checks such as `childPermission || masterPermission`. Bukkit/LuckPerms child inheritance must remain authoritative so an explicit child denial works.

## Test automation suggestions

- [x] Strict-codec, atomic-store, all-boundary recovery, restart-idempotence, scoped-blocking, malformed-input privacy, and no-filesystem-mutation tests for the publication journal.
- [x] Exact planned-path and independently durable backup/live/archive/staged-removal tests for every collision mode, including claimed-target and checksum-race failures.
- [x] Unit-test every filename placeholder.
- [x] Decouple configuration parsing enough to unit-test path containment/overlap, invalid values, reload rollback, and version 2 direct compatibility without a live Bukkit server.
- [x] Add proxy-sender tests for permission-filtered help, scoped tab completion, review/approval/history separation, staged-filename privacy, replacement separation, and explicit child denials.
- [x] Unit-test all seven output profiles with nested colors and resets.
- [x] Unit-test blank, one-page, 100-page, and writable pages containing 1,024 UTF-16 code units.
- [x] Package a redistributable Paper test harness using synthetic fixtures. The isolated local harness stays private.
- [x] Add the manual [trusted runner workflow](.github/workflows/bookexport.yml) for the canonical clean build and Oracle JDK 25/27. Verify its commands locally.
- [x] Verify class major version 69 and expanded `plugin.yml` as build assertions.
- [x] Add two isolated, plugin-only Paper tests to the manual CI entry point with private server inputs and no redistribution. Run both locally.

## Remaining external checks

- [ ] Verify remaining English technical fallbacks with a Dutch-speaking reviewer and test graphical assistive output.
- [ ] Approve the proposed limits, markup permissions and retention terms for any production use. The example is private and local.
- [ ] Validate a manual dispatch on a trusted isolated runner when one is separately provisioned. The local script does not require GitHub access.

## Deliberately out of scope for now

- A direct CMI/CMILib API dependency: no API call is currently necessary.
- A PlaceholderAPI expansion: BookExport does not expose changing runtime values.
- Support for older Paper, Spigot, or Minecraft versions.
- Hot reload support through Bukkit `/reload` or plugin managers.
- Silent or unbacked replacement of existing exports.
- Automatic transaction replay, rollback, republish, archive completion, staged
  deletion, manifest promotion, journal cleanup, or CMI reload after a crash.
