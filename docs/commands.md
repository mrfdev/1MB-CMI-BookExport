# Commands

Paper registers `/bookexport` and its `/bexport` alias through `BasicCommand` during enable. Both names support every route.
Help and tab completion are permission-aware. Commands described as
console/player can be run by either sender type.

For a signed book in your main hand, try `/bexport preview`, then `/bexport stage`
and `/bexport mine`. In the tables, brackets indicate optional arguments and
angle brackets indicate required values. Clickable help leaves argument hints
out of the suggested command.

## Author and Public Commands

| Command | Context | Permission | Description |
| --- | --- | --- | --- |
| `/bookexport` | Player | `bookexport.export` | Process the held signed book using its signed title. It stages in staged mode and publishes directly in direct mode. |
| `/bookexport export [--offhand] [title]` | Player | `bookexport.export`; a supplied title also needs `bookexport.export.custom-title` | Explicitly follow the configured workflow. A book and quill requires a supplied title. |
| `/bookexport preview [--offhand] [title]` | Player | `bookexport.stage` or `bookexport.export` | Preview staging without writing. Shows a filename candidate, pages, UTF-8 bytes and possible markup warnings. |
| `/bookexport stage [--offhand] [title]` | Player | `bookexport.stage` or `bookexport.export` | Always stage a new draft for review. The receipt offers Copy filename, My drafts and Details. |
| `/bookexport mine [page]` | Player | `bookexport.stage` or `bookexport.export` | List your own managed staged books by server UUID, including superseded copies. |
| `/bookexport revise <staged-file>` | Player | `bookexport.stage` or `bookexport.export` | Stage the held book as a new version of your verified draft. Reuse its original filename base and preserve the previous review. |
| `/bookexport <title>` | Player | `bookexport.export` and `bookexport.export.custom-title` | Legacy shorthand following the configured workflow. Disabled by `strict-commands: true`. |
| `/bookexport info` | Console/player | `bookexport.info` | Show the player-facing introduction, installed version/build, compatibility, current workflow, useful starting commands, and canonical docs link. |
| `/bookexport version` | Console/player | `bookexport.info` | Exact alias for `/bookexport info`. It is reserved and never falls through to the legacy custom-title route. |
| `/bookexport help [command]` | Console/player | `bookexport.help` | Show permitted commands or help for a topic such as `stage`. |
| `/bookexport ? [command]` | Console/player | `bookexport.help` | Alias for `/bookexport help`. |

The main hand is the default. Use `/bexport preview --offhand`, then
`/bexport stage --offhand My Title` to choose the other hand. For a literal
title starting with a flag, use `/bexport stage -- --offhand`. A preview
warns about matching published names only with `bookexport.admin.list`.
The final name can still change if a file appears before the write.

A custom title on `preview`, `stage` or `export` also requires
`bookexport.export.custom-title`. Supply one for a book and quill. A signed
book can use its existing title. `revise` takes the old filename only, even
when the updated book is unsigned. The revision starts unreviewed and the old
draft becomes superseded. Only the new draft remains eligible for publication.

Use the explicit route when a title is also a reserved subcommand. For example,
`/bookexport stage info` stages a book with the requested title `info`, while
`/bookexport info` and `/bookexport version` open plugin information.

## File Lists

| Command | Context | Permission | Description |
| --- | --- | --- | --- |
| `/bookexport list [page]` | Console/player | `bookexport.admin.list` | List published text filenames. A bare positive number selects a published-list page. |
| `/bookexport list published [page]` | Console/player | `bookexport.admin.list` | List published filenames. |
| `/bookexport list staged [page]` | Console/player | `bookexport.admin.list.staged` | List staged drafts and their review state. |
| `/bookexport admin inbox [filter] [page]` | Console/player | `bookexport.admin.list.staged` | Filter staged drafts before pagination. For example, `/bexport admin inbox changes 2` opens page two of drafts returned for changes. |
| `/bookexport list archive [page]` | Console/player | `bookexport.admin.list.archive` | List archived published-draft copies. |
| `/bookexport list backups [page]` | Console/player | `bookexport.admin.list.backups` | List backups created before replacements. |
| `/bookexport admin list [published\|staged\|archive\|backups] [page]` | Console/player | Permission matching the selected scope | Administrative form of the same scoped list command. With no scope, it lists published files. |

Pages must be positive integers. A page number above the available range shows
the last page. Player list output has clickable navigation and copyable filenames.
Inbox filters are `all` (default), `unreviewed`, `changes` (staff requested
changes), `approved`, `changed` (file content changed), `legacy`, `blocked` and
`superseded`. The blocked filter reflects draft state and approval policy.
Use publication preview to check collisions and recovery restrictions.
For help on that command, use `/bexport help admin preview`. The shorter
`/bexport help preview` covers the author's held-book preview.

Review opens read-only details. Approve, Changes, Publish and Revise suggest a
command for deliberate submission. Keep the generated `--at` value intact. It
binds the action to the draft version shown. If the file or decision changes,
open the latest review or personal list. A normal staged row suggests `fail`.
An approved restore suggests `replace` only to an authorized publisher.

## Review and Publication

| Command | Context | Permission | Description |
| --- | --- | --- | --- |
| `/bookexport admin review <staged-file>` | Console/player | `bookexport.admin.review` | Check integrity, review state and markup warning counts without showing the body. |
| `/bookexport admin revisions <staged-file>` | Console/player | `bookexport.admin.review` | Show linked draft IDs, timestamps and changes in pages, UTF-16 units and bytes. |
| `/bookexport admin approve <staged-file>` | Console/player | `bookexport.admin.approve` | Approve the staged file's current exact bytes. A later change invalidates that approval. |
| `/bookexport admin changes <staged-file>` | Console/player | `bookexport.admin.approve` | Record a changes-requested decision and block publication until the current draft is approved. |
| `/bookexport admin preview <staged-file> [fail\|unique\|replace]` | Console/player | `bookexport.admin.publish` plus `bookexport.admin.replace` for replacement | Check proposed live, archive and backup names and markup warnings without writing. |
| `/bookexport admin restore <archive\|backups> <filename>` | Console/player | `bookexport.admin.publish` and `bookexport.admin.replace` | Stage a verified historical copy for separate approval and replacement. |
| `/bookexport admin publish <staged-file> [fail\|unique\|replace]` | Console/player | `bookexport.admin.publish`; `replace` also needs `bookexport.admin.replace` | Publish a verified staged draft. An omitted mode uses the configured default. |
| `/bookexport admin discard <staged-file>` | Console/player | `bookexport.admin.discard` | Preview moving a verified, unlinked native draft to private retained storage. |
| `/bookexport admin prune <manifest-id>` | Console/player | `bookexport.admin.prune` | Preview moving one eligible archived publication with its matching files. |
| `/bookexport admin history [page] [filters]` | Console/player | `bookexport.admin.history` | List retained publication records newest first. |
| `/bookexport admin history show <manifest-id>` | Console/player | `bookexport.admin.history` | Show one retained record using its complete UUID. |
| `/bookexport admin recovery` | Console/player | `bookexport.admin.recovery` | List incomplete publication transactions, starting at page 1. This is strictly read-only. |
| `/bookexport admin recovery list [page]` | Console/player | `bookexport.admin.recovery` | List incomplete or residual journal records newest first. Pages must be positive integers. |
| `/bookexport admin recovery show <transaction-id>` | Console/player | `bookexport.admin.recovery` | Reconcile one complete transaction UUID against current checksums without changing files. |

The `.txt` extension may be omitted from a staged filename; BookExport resolves a
single direct staged text file case-insensitively. Filenames containing spaces are
accepted. Use the complete filename with `.txt` if the last word of the name is
`fail`, `unique`, `replace`, or `replace-with-backup`, since publication treats a
matching final argument as the collision mode. Nested paths, traversal, symbolic
links, non-text files, and ambiguous case variants are rejected.

### Review before publication

Read the staged text outside Minecraft. Markup counts are advisory and cover
possible directives, interactive tags and placeholders. An empty warning list
does not establish that the text is safe. Staged scans require UTF-8 and accept
up to 8 MiB. The scanner estimates generated page markers from the current
configuration. If pagination settings changed after staging, double-check
authored markers against the file.

Use `admin review` before a decision. BookExport remembers recent reviews by
sender and filename for manually typed approval, changes and publication
commands. After a decision, review the new state before acting again. Typed
commands without a remembered review still use the current draft. With
`strict-approval: true`, an explicit approval of the current bytes is mandatory,
including for legacy files. With the default policy, publishing an unchanged
unreviewed or untracked file can record implicit approval.

Publication preview suggests the selected mode. It reserves no filenames.
Publication checks the plan again, so generated names may change.

### Publication modes

| Mode | Behavior |
| --- | --- |
| `fail` | Stop if a case-insensitive published name exists; otherwise publish under the staged filename. |
| `unique` | Add `_1`, `_2`, and later suffixes until an unused published name is available. |
| `replace` | Back up and atomically replace an existing published file. It is denied when no target exists. |

`replace-with-backup` is the configuration spelling and is also accepted as the
command-mode equivalent of `replace`; player help and completion use `replace`.
By default an administrator verifies the result, runs `/cmi reload` and checks the entry. See [optional refresh](integrations.md#cmi-refresh).

### Restoring a published file

Choose a recorded filename from `list archive` or `list backups`. An archive
contains the published text. A replacement backup contains the prior live text.
Use `admin restore archive <filename>` or `admin restore backups <filename>`.
The original live target must exist and its staging name must be free. Inspect
the new staged copy, run `admin review` and `admin approve`, then use
`admin preview <staged-file> replace` and `admin publish <staged-file> replace`.
Restores always require explicit approval and explicit replacement, which
creates another backup. Follow the [restore checks](troubleshooting.md#i-need-to-restore-an-older-result)
if a file or checksum is missing.

### History filters and retained files

Use `/bexport admin history 1 since=2026-12-01 outcome=explicit`. Optional
`until=YYYY-MM-DD` and `player=<server-uuid>` filters select an inclusive
UTC publication date range and the stager. The [operator guide](operations.md#staff-review)
lists every outcome. Navigation preserves the filters. `history show` takes a
full manifest UUID and no filters.

Discard and prune preview one record. Verify the count, bytes and ID, then
submit the suggested `--confirm` command as the same actor within two minutes.
The token is single-use. The published file stays in place. Check
[eligibility, retention receipts and recovery](operations.md#retention-procedure)
before using either command. Discard completion also needs staged-list access.
Prune ID completion also needs history access.

### Recovery inspection

Recovery syntax is deliberately strict: a page number is accepted only after
`recovery list`, and `show` requires the complete canonical UUID. UUID prefixes,
bare page numbers, unknown actions, and extra arguments are rejected. List and Show
never repair, retry, restore, delete, roll back, republish, finalize, or reload CMI.

## Status, Reload, and Diagnostics

| Command | Context | Permission | Description |
| --- | --- | --- | --- |
| `/bookexport admin` | Console/player | `bookexport.admin.status` | Show BookExport version/build, validated workflow, directory health, manifest health, aggregate recovery-journal health, output settings, and the last recorded failure. |
| `/bookexport status` | Console/player | `bookexport.admin.status` | Exact shortcut for `/bookexport admin status`. |
| `/bookexport admin status` | Console/player | `bookexport.admin.status` | Explicit form of `/bookexport admin`. |
| `/bookexport admin validate` | Console/player | `bookexport.admin.reload` | Check the candidate configuration and paths without writing or applying changes. Reload runs final write probes. |
| `/bookexport reload` | Console/player | `bookexport.admin.reload` | Reload and validate `config.yml`. |
| `/bookexport admin reload` | Console/player | `bookexport.admin.reload` | Administrative form of the same safe reload. |
| `/bookexport debug` or `/bookexport debug runtime` | Console/player | `bookexport.admin.debug.runtime` | Show version/build, Java, Paper, artifact, workflow, destination health, and the last failure. |
| `/bookexport debug book` | Player | `bookexport.admin.debug.book` | Inspect main-hand material, signed state, title/author presence, pages, and UTF-16 units without showing book content. |
| `/bookexport debug cmi` | Console/player | `bookexport.admin.debug.cmi` | Show detected CMI, CMILib, and PlaceholderAPI versions plus the selected CMI output settings. |
| `/bookexport debug workflow` | Console/player | `bookexport.admin.debug.workflow` | Show workflow mode, collision default, scope health/counts, manifest health, and the last failure. |
| `/bookexport debug preview [title]` | Player | `bookexport.admin.debug.preview`; a supplied title also needs `bookexport.export.custom-title` | Preview destination scope, proposed filename, page count, UTF-16 units, and UTF-8 bytes without writing a file. |
| `/bookexport admin debug [runtime\|book\|cmi\|workflow\|preview [title]]` | Same as selected diagnostic | Selected debug child permission; preview title rule still applies | Administrative form of the debug family. Omitting a detail selects `runtime`. |

A rejected configuration reload leaves the previously validated runtime settings
active. Installing or updating the plugin JAR still requires a clean server
restart; Bukkit `/reload` and hot-reload plugin managers are unsupported.

## Timing and safe retries

Wait for the BookExport enabled message. During startup, commands report that
initialization is still in progress. Held books are copied into immutable snapshots
on the server thread. A single worker handles rendering, file operations and
verification. The queue holds at most 32 waiting requests. A busy response means
the operation was never accepted.

Queued actions check the same online session, permissions and active configuration
before work starts. A successful reload invalidates queued requests for the old
settings. The plugin checks again before displaying results. A disconnect can hide
a reply to an already-started write. Inspect files, history and recovery before
retrying. Shutdown drops queued work and gives an active operation a bounded
window to finish.

## Console and Completion Notes

- Preview, export and stage support explicit offhand selection. Revise and held-book diagnostics read the main hand. Personal drafts require a player.
- Console can use all admin routes except held-book diagnostics and debug preview.
  Use the full UUID printed in console history and recovery lists for `show`.
  In chat, click the shortened ID to copy the full value.
- Dynamic completions use an in-memory snapshot refreshed in the background. After an external edit, allow a few seconds and request completion again. Commands always resolve current files and checksums.
- Staged-filename completion requires both the action permission and
  `bookexport.admin.list.staged`, preventing an action-only sender from enumerating
  private draft names.
- Replacement completion appears only with `bookexport.admin.replace`.
- History detail completion exposes complete record IDs only to senders with
  `bookexport.admin.history`.
- Recovery detail completion exposes complete transaction IDs only to senders with
  `bookexport.admin.recovery`. Ordinary status and workflow diagnostics expose only
  aggregate recovery health, not IDs, actors, filenames, or checksums.
