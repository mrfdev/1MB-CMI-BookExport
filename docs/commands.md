# Commands

Paper registers `/bookexport` and its `/bexport` alias through `BasicCommand` during enable. Both names support every route.
Help and tab completion are permission-aware. Commands described as
console/player can be run by either sender type.

## Author and Public Commands

| Command | Context | Permission | Description |
| --- | --- | --- | --- |
| `/bookexport` | Player | `bookexport.export` | Process the held signed book using its signed title. It stages in staged mode and publishes directly in direct mode. |
| `/bookexport export [title]` | Player | `bookexport.export`; a supplied title also needs `bookexport.export.custom-title` | Explicitly follow the configured workflow. A book and quill requires a supplied title. |
| `/bookexport stage [title]` | Player | `bookexport.export`; a supplied title also needs `bookexport.export.custom-title` | Always create a staged draft, even when the configured workflow is direct. A book and quill requires a supplied title. |
| `/bookexport <title>` | Player | `bookexport.export` and `bookexport.export.custom-title` | Legacy custom-title shorthand that follows the configured workflow. Prefer the explicit `export` or `stage` form. |
| `/bookexport info` | Console/player | `bookexport.info` | Show the player-facing introduction, installed version/build, compatibility, current workflow, useful starting commands, and canonical docs link. |
| `/bookexport version` | Console/player | `bookexport.info` | Exact alias for `/bookexport info`. It is reserved and never falls through to the legacy custom-title route. |
| `/bookexport help` | Console/player | `bookexport.help` | Show help filtered by the sender's permissions. Player-only commands still require a held item. |
| `/bookexport ?` | Console/player | `bookexport.help` | Alias for `/bookexport help`. |

Use the explicit route when a title is also a reserved subcommand. For example,
`/bookexport stage info` stages a book with the requested title `info`, while
`/bookexport info` and `/bookexport version` open plugin information.

## File Lists

| Command | Context | Permission | Description |
| --- | --- | --- | --- |
| `/bookexport list [page]` | Console/player | `bookexport.admin.list` | List published text filenames. A bare positive number selects a published-list page. |
| `/bookexport list published [page]` | Console/player | `bookexport.admin.list` | List published filenames. |
| `/bookexport list staged [page]` | Console/player | `bookexport.admin.list.staged` | List staged drafts and their review state. |
| `/bookexport list archive [page]` | Console/player | `bookexport.admin.list.archive` | List archived published-draft copies. |
| `/bookexport list backups [page]` | Console/player | `bookexport.admin.list.backups` | List backups created before replacements. |
| `/bookexport admin list [published\|staged\|archive\|backups] [page]` | Console/player | Permission matching the selected scope | Administrative form of the same scoped list command. With no scope, it lists published files. |

Pages must be positive integers. A page number above the available range shows
the last page. Player list output has clickable navigation and copyable filenames.
Staged entries show only actions allowed by the sender's
permissions. Review opens read-only details; Approve, Changes, and Publish place a
command in chat for deliberate submission. A suggested Publish action always uses
the safe `fail` mode.

## Review and Publication

| Command | Context | Permission | Description |
| --- | --- | --- | --- |
| `/bookexport admin review <staged-file>` | Console/player | `bookexport.admin.review` | Recalculate current integrity and show content-free draft and review metadata. It does not display or change the book text. |
| `/bookexport admin approve <staged-file>` | Console/player | `bookexport.admin.approve` | Approve the staged file's current exact bytes. A later change invalidates that approval. |
| `/bookexport admin changes <staged-file>` | Console/player | `bookexport.admin.approve` | Record a changes-requested decision and block publication until the current draft is approved. |
| `/bookexport admin publish <staged-file> [fail\|unique\|replace]` | Console/player | `bookexport.admin.publish`; `replace` also needs `bookexport.admin.replace` | Publish a verified staged draft. An omitted mode uses the configured default. |
| `/bookexport admin history [page]` | Console/player | `bookexport.admin.history` | List retained publication records newest first. |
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

Publication modes behave as follows:

| Mode | Behavior |
| --- | --- |
| `fail` | Stop if a case-insensitive published name exists; otherwise publish under the staged filename. |
| `unique` | Add `_1`, `_2`, and later suffixes until an unused published name is available. |
| `replace` | Back up and atomically replace an existing published file. It is denied when no target exists. |

`replace-with-backup` is the configuration spelling and is also accepted as the
command-mode equivalent of `replace`; player help and completion use `replace`.
After verifying a publication that CMI should display, an administrator runs
`/cmi reload` to load the CustomText file.

Recovery syntax is deliberately strict: a page number is accepted only after
`recovery list`, and `show` requires the complete canonical UUID. UUID prefixes,
bare page numbers, unknown actions, and extra arguments are rejected. List and Show
never repair, retry, restore, delete, roll back, republish, finalize, or reload CMI.

## Status, Reload, and Diagnostics

| Command | Context | Permission | Description |
| --- | --- | --- | --- |
| `/bookexport admin` | Console/player | `bookexport.admin.status` | Show BookExport version/build, validated workflow, directory health, manifest health, aggregate recovery-journal health, output settings, and the last recorded failure. |
| `/bookexport status` | Console/player | `bookexport.admin.status` | Exact shortcut for `/bookexport admin status`, including generated artifact, Java target, Paper stable release, and compile API metadata. |
| `/bookexport admin status` | Console/player | `bookexport.admin.status` | Explicit form of `/bookexport admin`. |
| `/bookexport reload` | Console/player | `bookexport.admin.reload` | Reload and validate `config.yml`. |
| `/bookexport admin reload` | Console/player | `bookexport.admin.reload` | Administrative form of the same safe reload. |
| `/bookexport debug` or `/bookexport debug runtime` | Console/player | `bookexport.admin.debug` | Show version/build, Java, Paper, artifact, workflow, destination health, and the last failure. |
| `/bookexport debug book` | Player | `bookexport.admin.debug` | Inspect main-hand material, signed state, title/author presence, pages, and UTF-16 units without showing book content. |
| `/bookexport debug cmi` | Console/player | `bookexport.admin.debug` | Show detected CMI, CMILib, and PlaceholderAPI versions plus the selected CMI output settings. |
| `/bookexport debug workflow` | Console/player | `bookexport.admin.debug` | Show workflow mode, collision default, scope health/counts, manifest health, and the last failure. |
| `/bookexport debug preview [title]` | Player | `bookexport.admin.debug`; a supplied title also needs `bookexport.export.custom-title` | Preview destination scope, proposed filename, page count, UTF-16 units, and UTF-8 bytes without writing a file. |
| `/bookexport admin debug [runtime\|book\|cmi\|workflow\|preview [title]]` | Same as selected diagnostic | `bookexport.admin.debug`; preview title rule still applies | Administrative form of the debug family. Omitting a detail selects `runtime`. |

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

- Export, stage, held-book diagnostics, and preview require a player because they
  read the main-hand item.
- Console can use information, help, lists, review decisions, publication,
  history, read-only recovery inspection, status, reload, and non-book diagnostics.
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
