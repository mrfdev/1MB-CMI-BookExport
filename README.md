# BookExport

BookExport is a Paper 26.4.1 administration plugin that turns a written book or book and quill into a UTF-8 `.txt` file. Its CMI output profile preserves Minecraft page order, colors, decorations, blank lines, Unicode text, and placeholder-looking tokens while producing valid CMI CustomText pagination.

Fresh installations use a review-first workflow. An author stages a draft, a trusted administrator reviews it, and an administrator publishes it into CMI's CustomText directory. Existing version 1 and 2 configurations continue in direct compatibility mode until an administrator deliberately migrates them.

BookExport 2.3.0 adds explicit offhand selection, Markdown and plain text, filtered history, and confirmed retention. The [operator guide](docs/operations.md) covers the optional settings and recovery steps. Before upgrading, read the [changelog](CHANGELOG.md) and [rollback notes](docs/installation.md#rollback).

Canonical player documentation: [docs.1moreblock.com/custom-server-plugins/bookexport/](https://docs.1moreblock.com/custom-server-plugins/bookexport/)

## From book to publication

| Who | First step | Follow-up |
| --- | --- | --- |
| Author | Hold a signed book and run `/bexport preview` | `/bexport stage`, then `/bexport mine`. Give staff the copied filename. |
| Revising author | Hold the updated book and select Revise in `/bexport mine` | Confirm the suggested command and send staff the new filename. |
| Reviewer | `/bexport admin inbox unreviewed` | Read the file, check Review, then suggest Approve or Changes. |
| Publisher | `/bexport admin preview rules.txt fail` | Check the destination, submit Publish, then refresh CMI after success. |

For a book and quill, supply a title such as `/bexport preview Server Rules`. Use `/bexport help stage` for an example. The [command reference](docs/commands.md) lists all actions and the [roadmap](TODO.md) tracks follow-up work.

## Compatibility

| Component | Supported target |
| --- | --- |
| Server | Paper 26.4.1 only |
| Compile API | `io.papermc.paper:paper-api:26.4.1.build.91-beta` |
| Maintained server | Paper 26.4.1 BETA build 91 (`paper-26.4.1-91.jar`) |
| Also tested | Paper 26.4.1 compatibility build 90, using the same plugin JAR |
| Java bytecode | Java 25 |
| Compiler | Oracle JDK 25.0.5.1 |
| Test and local smoke JVM | Oracle JDK 27.0.1.1 |
| Build tool | Gradle 9.9.4 wrapper |
| BookExport | `2.3.0` (release build `036`) |

Older Minecraft, Paper, Spigot, and Java releases are intentionally unsupported.

## Documentation

The README gives a technical overview. Focused source pages are available for readers and for the namespace-safe central documentation importer:

| Page | Audience and purpose |
| --- | --- |
| [Player guide](docs/player-guide.md) | Friendly introduction, trusted-author workflow, commands, limits, and important consequences |
| [Commands](docs/commands.md) | Complete command, alias, console/player, and click-action reference |
| [Permissions](docs/permissions.md) | Defaults, inheritance, replacement separation, and legacy aliases |
| [Placeholders](docs/placeholders.md) | Filename and pagination tokens plus PlaceholderAPI behavior |
| [Configuration](docs/configuration.md) | Every setting, validation rule, persistence behavior, reload, and version 2 migration |
| [Installation](docs/installation.md) | Java/Paper requirements, build, clean install, update, and readiness checks |
| [Integrations](docs/integrations.md) | Exact CMI, CMILib, PlaceholderAPI, LuckPerms, and Vault relationships |
| [Troubleshooting](docs/troubleshooting.md) | Controlled failure states and recovery guidance |
| [Importer manifest](docs/plugin-docs.yml) | Stable project identity for the central 1MoreBlock documentation system |

For a new local server, start with the [reviewed example](examples/reviewed.yml).
The [operator guide](docs/operations.md) covers staff decisions, private source
copies and retained files. The [local testing guide](docs/local-testing.md)
covers the build sequence, both Paper fixtures and synthetic books.

## Feature introduction

Use Minecraft's book editor as an in-game content authoring tool. Hold a finished book and run `/bookexport`. On a fresh installation, BookExport writes a staged draft for staff review instead of immediately changing a live CMI text. A publisher can inspect the draft outside Minecraft, verify its content-free manifest in-game, record an approval or changes request, and publish it with an explicit command.

With the default CMI profile, the result starts with `<AutoPage>` and places `<NextPage>` only between Minecraft pages, so CMI page 1 matches Minecraft page 1.

Typical uses include:

- Drafting and publishing CMI CustomText rules, guides, news, help, and event pages
- Reviewing player-authored server copy before it becomes live
- Archiving published revisions and backing up replaced texts
- Archiving written books as readable UTF-8 text
- Converting Minecraft colors into CMI, MiniMessage, ampersand, section-sign, or plain text

## Features

- Reads signed books and books and quills from the main hand by default. Choose `--offhand` explicitly for preview, stage and export.
- Uses the signed title automatically or an explicit custom title.
- Provides unambiguous `/bookexport export [--offhand] [title]` and `/bookexport stage [--offhand] [title]` routes for titles that match subcommands.
- Stages normal exports by default on config version 3; explicit `stage` always stages, even in direct mode.
- Creates an atomic `<draft>.bookexport-manifest.properties` sidecar for each managed staged draft.
- Claims a content-free `<draft>.bookexport-creating` marker before exposing a native staged `.txt`, so an interrupted pair creation fails closed instead of being mistaken for a legacy draft.
- Records stable manifest ID, origin, intended and actual filenames, creator/adopter and book-author metadata, UTC creation/adoption time, page/unit/byte counts, and SHA-256 without storing page content.
- Records exact review and publication states, actors, timestamps, checksums, collision mode, final filename, archive, backup, and outcome.
- Provides review, approval, changes-requested, and paginated history commands while keeping approval recommended and publication backward compatible.
- Publishes reviewed drafts with `fail`, `unique`, or backed-up `replace` collision behavior.
- Detects managed drafts changed after staging or approval and blocks unsafe publication until their manifest is reviewed and approved again.
- Attempts an atomic manifest checkpoint immediately after each committed live publication and before archival; a stored pending record blocks repeat publication, and an archival failure retains the draft.
- Plans exact live, archive, and optional backup filenames, then stores a durable content-free transaction before any backup or live mutation.
- Uses a non-blocking cooperative lock for direct and reviewed publication so another BookExport writer cannot mutate the same published destination concurrently.
- Reconciles interrupted transactions by checksum at startup and through read-only recovery list/show commands; it never automatically retries, rolls back, deletes, republishes, finalizes, cleans up, or reloads CMI.
- Preserves page order and page boundaries without reflowing or truncating valid book content.
- Produces correct CMI pagination: controlled `<AutoPage>` first line and `<NextPage>` only between pages.
- Preserves CMI and PlaceholderAPI-looking tokens for CMI to resolve for the eventual viewer.
- Converts validated Minecraft colors and decorations to `vanilla`, `legacy`, `strip`, `cmi`, `mini`, `plain` or `markdown` output.
- Uses normalized Unicode-aware filenames with configurable templates, lowercasing, length limits, and collision suffixes.
- Writes complete UTF-8 temporary files before collision-safe moves.
- Lists published, staged, archived, or backup files with chat-safe pagination and clickable controls for players.
- Shows staged review status and safe Review, Approve, Changes, and Publish suggestions without executing a mutating action immediately.
- Validates all workflow paths and configuration during startup and reload.
- Offers player-safe `info` and `help`, plus trusted `admin` and `debug` diagnostics.
- Retains the old `exportbook.*` permission nodes as compatibility aliases.
- Treats compiler warnings as errors and includes unit tests for high-risk conversion and storage logic.

## Requirements and optional integrations

Paper supplies the plugin API and Adventure at runtime. JUnit and the aligned Adventure test dependencies are not bundled. BookExport does not call the APIs of CMI, CMILib, PlaceholderAPI, Vault, or LuckPerms.

The verification stack uses these optional plugins.

| Plugin | Tested version | Relationship to BookExport |
| --- | --- | --- |
| CMI | 9.8.12.3 | Optional consumer of published CustomText files |
| CMILib | 1.6.1.6 | CMI's dependency, not BookExport's dependency |
| PlaceholderAPI | 2.12.4-DEV-270 | Optional; CMI can resolve preserved tokens at display time |
| LuckPerms | 5.5.98 and 5.5.103 | Optional Bukkit permission provider |
| Vault | 1.7.4 filename, 1.7.3-CMI embedded | Present for the CMI stack only |

Do not add these plugins to BookExport's Gradle dependencies unless BookExport later begins calling their APIs.

## Installation

The verified main file is `build/libs/1MB-BookExport-v2.3.0-036-j25-26.4.1.jar`. Use `./gradlew verifyReleaseMetadata` to verify the retained artifacts before an authorized installation. A clean compile creates a new candidate and consumes a new number.

1. Schedule a clean stop and suspend other writers. Back up the existing plugin, data, transaction journals and published text as one set. Include CMI CustomText even on a first install.
2. With the server stopped, place only the verified main JAR in `plugins/`. Move any previous BookExport JAR out of plugin discovery. Keep the sources and Javadoc JARs outside the server.
3. Start Paper and wait for BookExport's own enabled line. Check `/version BookExport`, `/bookexport info`, `/bexport version` and `/bookexport admin status`. Confirm the artifact, workflow, five writable directories and a clear recovery journal.
4. Fresh configurations use version 3, staged mode and collision policy `fail`. Existing version 1 and 2 files retain direct behavior until [deliberate migration](#migrating-a-version-2-configuration). No files are moved during migration.

See [installation and rollback](docs/installation.md) for the complete procedure. Never hot-reload the plugin.

## Admin-player quick start

1. Give a trusted staff player the non-replacing master node using their verified server UUID. Use the connected player's actual UUID or a trusted local server record, including for Floodgate players. Stop if the identity is ambiguous.

   ```text
   /lp user <server-uuid> permission set bookexport.admin true
   ```

2. Put a written book or book and quill in the player's main hand.
3. Preview the rendered output without writing a file:

   ```text
   /bookexport preview Server Rules
   ```

4. Stage the book. With the packaged version 3 config, `/bookexport` and `/bookexport export` also stage:

   ```text
   /bookexport stage Server Rules
   ```

5. List the generated draft, then inspect its manifest and verify its current SHA-256:

   ```text
   /bookexport list staged
   /bookexport admin review server_rules.txt
   ```

6. After reviewing the `.txt` content, record approval of its current bytes:

   ```text
   /bookexport admin approve server_rules.txt
   ```

   With the default policy, approval is recommended for unchanged unreviewed or untracked drafts. Use `strict-approval: true` to require it. If a managed draft changes, is marked changes-requested, or has a corrupt manifest, BookExport blocks publication until it is reviewed and approved or repaired.

7. Run `/bookexport admin preview server_rules.txt fail` and check the proposed filename. Click the fresh Publish action. It fills in a command but does not run it. Review the command and press Enter, or type it directly:

   ```text
   /bookexport admin publish server_rules.txt fail
   ```

8. After successful publication, reload CMI and open the published text if CMI is enabled.

   ```text
   /cmi reload
   /cmi ctext server_rules <player>
   ```

The packaged configuration leaves automatic refresh off. Check whether a [full CMI reload](docs/integrations.md#cmi-refresh) was requested before repeating it.

With the default policy, an unchanged unreviewed or legacy draft remains publishable for compatibility. That publication records the publisher as the implicit approving actor, including the exact published SHA-256. Explicit approval is still the recommended staff workflow because it makes the review boundary and reviewed bytes visible before publication.

The `bookexport.admin` master node does **not** include `bookexport.admin.replace`. Grant the latter separately only to administrators who may replace a live text after BookExport creates a backup.

Only grant export and staging access to trusted authors. Book content is intentionally preserved, so CMI directives, interactive tags, and PlaceholderAPI tokens written into a book may become active when CMI displays the published file.

## Commands

| Command | Description | Permission |
| --- | --- | --- |
| `/bexport ...` | Alias for any `/bookexport ...` route | Same as the routed command |
| `/bookexport` | Process a signed written book using its title; stages in staged mode and publishes directly in direct mode | `bookexport.export` |
| `/bookexport export [--offhand] [title]` | Explicit normal-workflow export; title is required for book and quill | `bookexport.export`; a custom title also needs `bookexport.export.custom-title` |
| `/bookexport preview [--offhand] [title]` | Preview staging and check for potential markup | `bookexport.stage` or `bookexport.export`, plus custom-title for a supplied title |
| `/bookexport stage [--offhand] [title]` | Always stage the held book | Same as preview |
| `/bookexport mine [page]` | List personal drafts by server UUID | `bookexport.stage` or `bookexport.export` |
| `/bookexport revise <file>` | Create a linked draft from the updated book | Same as mine |
| `/bookexport admin inbox [filter] [page]` | Filter staged review decisions | `bookexport.admin.list.staged` |
| `/bookexport admin revisions <file>` | Compare counts across revisions | `bookexport.admin.review` |
| `/bookexport admin preview <file> [mode]` | Check publication without changes | Same permissions as publication |
| `/bookexport admin restore <scope> <file>` | Stage a verified historical copy | Publish and independent replace grants |
| `/bookexport admin validate` | Check configuration without applying it | `bookexport.admin.reload` |
| `/bookexport <title>` | Legacy shorthand for a custom-title normal-workflow export | `bookexport.export` and `bookexport.export.custom-title` |
| `/bookexport info` | Introduce BookExport, show installed version/build and compatibility, suggest starting commands, and open the canonical docs or source | `bookexport.info` |
| `/bookexport version` | Exact alias for `/bookexport info`; it never becomes a legacy export title | `bookexport.info` |
| `/bookexport help [command]` or `/bookexport ? [command]` | Show only commands the sender may use | `bookexport.help` |
| `/bookexport status` | Exact shortcut for the generated-metadata-backed admin status | `bookexport.admin.status` |
| `/bookexport admin [status]` | Show validated workflow settings and directory health | `bookexport.admin.status` |
| `/bookexport admin list [page]` | List published `.txt` files; published is the backward-compatible default scope | `bookexport.admin.list` |
| `/bookexport admin list <published\|staged\|archive\|backups> [page]` | List files in an explicit workflow scope | Matching `bookexport.admin.list...` permission |
| `/bookexport admin review <staged-file>` | Show the draft manifest, review state, and current integrity without displaying content | `bookexport.admin.review` |
| `/bookexport admin approve <staged-file>` | Approve the draft's current SHA-256; later changes invalidate that approval | `bookexport.admin.approve` |
| `/bookexport admin changes <staged-file>` | Mark a managed draft changes-requested and revoke its approval | `bookexport.admin.approve` |
| `/bookexport admin discard <staged-file>` | Preview a private retained copy of an unlinked native draft | `bookexport.admin.discard` |
| `/bookexport admin prune <manifest-id>` | Preview retention of a finalized publication bundle | `bookexport.admin.prune` |
| `/bookexport admin history [page] [filters]` | List pending/finalized publication records newest first | `bookexport.admin.history` |
| `/bookexport admin history show <manifest-id>` | Show one retained publication record by its stable UUID | `bookexport.admin.history` |
| `/bookexport admin recovery` or `/bookexport admin recovery list [page]` | List interrupted or residual publication journals newest first without changing files | `bookexport.admin.recovery` |
| `/bookexport admin recovery show <transaction-id>` | Checksum-reconcile one complete transaction UUID without changing files | `bookexport.admin.recovery` |
| `/bookexport admin publish <staged-file> [fail\|unique\|replace]` | Publish a staged draft; omitted mode uses `publish-collision-mode` | `bookexport.admin.publish`; `replace` also needs `bookexport.admin.replace` |
| `/bookexport admin reload` | Reload and validate `config.yml` | `bookexport.admin.reload` |
| `/bookexport admin debug [runtime\|book\|cmi\|workflow\|preview [title]]` | Use the complete read-only debug family through the admin route | Selected debug child permission; a custom preview title also needs `bookexport.export.custom-title` |
| `/bookexport list [page]` | Backward-compatible published-list shortcut | `bookexport.admin.list` |
| `/bookexport list <published\|staged\|archive\|backups> [page]` | Scoped list shortcut | Matching list permission |
| `/bookexport reload` | Compatibility shortcut for admin reload | `bookexport.admin.reload` |
| `/bookexport debug [runtime]` | Show Java, Paper, build, and failure diagnostics | `bookexport.admin.debug.runtime` |
| `/bookexport debug book` | Inspect held-book type and size without showing content | `bookexport.admin.debug.book` |
| `/bookexport debug cmi` | Show detected CMI stack and renderer settings | `bookexport.admin.debug.cmi` |
| `/bookexport debug workflow` | Show config compatibility mode, workflow directories, counts, and collision mode | `bookexport.admin.debug.workflow` |
| `/bookexport debug preview [title]` | Preview destination scope, sanitized filename candidate, pages, UTF-16 units, and bytes without writing | `bookexport.admin.debug.preview`; a custom title also needs `bookexport.export.custom-title` |

All information, administration, review, history, recovery, list, publish, and debug commands work from the console except held-book inspection, preview, and export/stage.

When multiple list pages exist, player Previous/Next controls run the adjacent list command and preserve the selected scope. A filename can be clicked to copy it. Staged rows identify unreviewed, approved, changes-requested, changed, already-published, association-mismatch, missing, corrupt, or legacy state and expose only actions the sender may use. Review is read-only; Approve, Changes, and Publish controls suggest commands for deliberate submission. Normal staged rows suggest explicit `fail`. A verified and approved restoration can only suggest `replace` for a separately authorized publisher. Console output remains readable, and console publishers type the explicit command manually.

Use `/bexport admin history outcome=explicit` to inspect publication history.
Optional filters include `player=<server-uuid>` and UTC `since` / `until` dates.
See the [command reference](docs/commands.md#history-filters-and-retained-files)
for the full list and the two-minute confirmation procedure.

## Command examples

```text
# Stage a signed book using its signed title in the default workflow
/bookexport

# Explicitly stage any held book under a chosen title
/bookexport stage July News

# Follow the configured workflow under a chosen title
/bookexport export July News

# Export a title that is also a reserved subcommand
/bookexport export info

# Inspect runtime and workflow health
/bookexport info
/bookexport version
/bookexport status
/bookexport admin status
/bookexport debug runtime
/bookexport debug cmi
/bookexport debug workflow

# Preview without writing
/bookexport debug preview July News

# List workflow scopes and preserve scope while paging
/bookexport list
/bookexport list published 2
/bookexport list staged
/bookexport admin list archive 1
/bookexport admin list backups

# Inspect, approve, or request changes without exposing draft content
/bookexport admin review july_news.txt
/bookexport admin approve july_news.txt
/bookexport admin changes july_news.txt

# Browse content-free manifest history and inspect a stable record
/bookexport admin history 2
/bookexport admin history show 123e4567-e89b-12d3-a456-426614174000

# Inspect interrupted publication metadata without changing any file
/bookexport admin recovery list
/bookexport admin recovery show 323e4567-e89b-12d3-a456-426614174000

# Publish only when no case-insensitive target exists
/bookexport admin publish july_news.txt fail

# Publish under july_news_1.txt when july_news.txt already exists
/bookexport admin publish july_news.txt unique

# Replace july_news.txt after creating a timestamped backup
/bookexport admin publish july_news.txt replace

# Apply an edited config safely
/bookexport admin reload
```

## Permissions

| Permission | Default | Purpose |
| --- | --- | --- |
| `bookexport.admin` | OP | Grants routine export, review, publication, history, recovery inspection, listing, reload and diagnostics |
| `bookexport.stage` | False | Allow staging, preview, personal drafts and revisions without direct export |
| `bookexport.export` | OP | Process the held book through the configured workflow or explicit `stage` route |
| `bookexport.export.custom-title` | OP | Override the signed title or name a writable-book export |
| `bookexport.info` | Everyone | View public plugin and compatibility information |
| `bookexport.help` | Everyone | View permission-filtered help |
| `bookexport.admin.status` | OP | View paths, settings, and output health |
| `bookexport.admin.list` | OP | List published filenames |
| `bookexport.admin.list.staged` | OP | List staged draft filenames and receive publish suggestions |
| `bookexport.admin.list.archive` | OP | List archived draft filenames |
| `bookexport.admin.list.backups` | OP | List replacement backup filenames |
| `bookexport.admin.review` | OP | View manifest metadata, review state, and current checksum integrity |
| `bookexport.admin.approve` | OP | Approve the current draft bytes or mark a draft changes-requested |
| `bookexport.admin.history` | OP | List and inspect retained publication records |
| `bookexport.admin.recovery` | OP | List and inspect content-free journal state and checksum observations; cannot mutate files |
| `bookexport.admin.publish` | OP | Publish staged drafts with `fail` or `unique`, and enter the publish workflow |
| `bookexport.admin.replace` | False | Use the backed-up `replace` collision mode; independent and not inherited by `bookexport.admin` |
| `bookexport.admin.reload` | OP | Reload configuration |
| `bookexport.admin.debug` | OP | Grants all five diagnostic children. Grant individual `.runtime`, `.workflow`, `.cmi`, `.book` or `.preview` nodes for a narrower role. |
| `bookexport.admin.discard` | False | Confirm moving a native draft into private retained storage |
| `bookexport.admin.prune` | False | Confirm moving one old publication and its matching files into private retained storage |
| `bookexport.admin.refresh` | False | Request a full CMI reload when enabled |
| `bookexport.export.cmi-markup` | False | Submit potential CMI directives with markup restrictions enabled |
| `bookexport.export.placeholder-markup` | False | Submit potential placeholder syntax with markup restrictions enabled |

Legacy aliases remain available for existing LuckPerms data:

| Legacy node | Default | Grants |
| --- | --- | --- |
| `exportbook.command` | False | `bookexport.admin` with the same exclusions |
| `exportbook.export` | False | `bookexport.export` and `bookexport.export.custom-title` |
| `exportbook.list` | False | Published listing through `bookexport.admin.list` |
| `exportbook.help` | False | `bookexport.help` |
| `exportbook.reload` | False | `bookexport.admin.reload` |

BookExport relies on Bukkit permission inheritance. It does not manually bypass a denied child node when a master node is present. Replacement is intentionally outside both the current and legacy master nodes.

## Staged publishing workflow

### Workflow modes

| Mode | Normal `/bookexport` and `export` behavior | Explicit `stage` behavior |
| --- | --- | --- |
| `staged` | Write a unique draft into `staging-directory` | Write a unique draft into `staging-directory` |
| `direct` | Write immediately into `exported-books-directory` with a unique suffix when needed | Still write a unique draft into `staging-directory` |

Fresh config version 3 files default to `staged`. Existing version 2 files load in `direct` compatibility mode, regardless of any undeclared workflow key, until deliberately migrated.

### File scopes

| Scope | Default directory | Contents | List permission |
| --- | --- | --- | --- |
| `published` | `~/plugins/CMI/CustomText/` | Live CMI CustomText files | `bookexport.admin.list` |
| `staged` | `plugins/BookExport/staging/` | Drafts awaiting review | `bookexport.admin.list.staged` |
| `archive` | `plugins/BookExport/archive/` | Timestamped copies of successfully published drafts | `bookexport.admin.list.archive` |
| `backups` | `plugins/BookExport/backups/` | Timestamped copies created before replacement | `bookexport.admin.list.backups` |

`/bookexport list [page]` and `/bookexport admin list [page]` continue to mean the published scope for backward compatibility.

Manifest sidecars and transaction journals are workflow metadata rather than additional `.txt` scopes. They are excluded from normal file lists and are never copied into CMI's CustomText directory.

### Draft manifests and review state

A managed staged file such as `server_rules.txt` has a strict UTF-8 properties sidecar named `server_rules.txt.bookexport-manifest.properties`. The sidecar uses schema version 1, a monotonically increasing revision, and a stable UUID so its record remains unambiguous even when `unique` publication changes the final filename or a later draft reuses the intended filename.

Each manifest records content-free provenance and integrity data:

| Group | Recorded fields |
| --- | --- |
| Identity | Schema version, stable manifest UUID, revision, and origin (native, legacy-adopted or restored) |
| Names | Intended filename and actual staged filename |
| Source | Native creator name/UUID, signed book author when present, and UTC creation time; a legacy record instead identifies the adopter and adoption time |
| Size | Source pages, Java UTF-16 units, and rendered UTF-8 bytes; unavailable legacy source counts remain explicitly unknown |
| Initial integrity | SHA-256 of the staged `.txt` bytes |
| Review | `unreviewed`, `approved`, or `changes-requested`; decision actor/time, exact reviewed byte count and SHA-256, and whether approval was implicit |
| Publication | `staged`, `published-archive-pending`, or `published`; publisher, UTC publication time, collision mode, and final filename |
| Outcome | Published SHA-256 (the exact effective review fingerprint), archive filename, and replacement backup filename/byte count/SHA-256 when applicable |

The manifest never contains Minecraft page text or the rendered CustomText body. Server-log audit messages likewise omit those bodies; they intentionally include private metadata such as filenames, actors, stable IDs, counts, and checksums.

The default policy keeps implicit approval available. Set `strict-approval: true` for mandatory approval of every staged publication. This does not change direct exports.

- Review shortcuts carry a draft ID, revision and SHA-256 when managed, or a SHA-256 for legacy files. If the file or decision changes, reopen Review. Manual actions also use the last explicit review remembered for the actor and name while that selection remains in memory.
- A rejected collision, quota check or recovery blocker leaves review status unchanged. Read-only publication previews do not reserve names.
- A revision is a separate staged file. The old file and decision remain available. A hidden `.bookexport-revision-<old-id>.link` in staging blocks the old file and records the relationship. Keep these links with the workflow backup.
- To restore, use `admin restore archive <filename>` or `admin restore backups <filename>`. Verify and approve the copy and publish with explicit `replace`. Every restore requires a matching history checksum and another backup. Older plugin versions cannot interpret restored origins or supersession links. Roll back using a complete matching snapshot.


- A newly staged managed draft starts `unreviewed` with publication state `staged`.
- `/bookexport admin review <file>` recalculates integrity and shows manifest metadata without showing the draft body.
- `/bookexport admin approve <file>` approves its current bytes and stores the reviewing actor, time, and SHA-256.
- `/bookexport admin changes <file>` records changes-requested and revokes approval. It must be approved before publication.
- An unchanged `unreviewed` managed draft may still be published for compatibility. Publication records the publisher as the implicit approving actor.
- A staged legacy `.txt` file without a sidecar may still be published. Its new record uses a legacy origin, preserves unknown source fields as unknown, and records the publisher's implicit approval.
- If a managed draft's bytes no longer match the checksum that defines its current review state, publication stops and retains the draft until an administrator reviews and approves the changed bytes.
- A corrupt managed manifest fails closed. Repair or restore the sidecar before publication; BookExport does not silently treat it as an untracked legacy file.
- A malformed or case-ambiguous active sidecar is omitted only from history discovery so unrelated valid publication records remain listable. Direct review, approval, changes, and publication still fail closed for that draft, and status counts the error.
- A leftover `.bookexport-creating` marker also fails closed. It identifies an interrupted native stage operation whose source metadata must not be silently replaced by legacy adoption.

`/bookexport admin history [page]` lists retained pending or finalized publication records newest first. `/bookexport admin history show <manifest-id>` shows the content-free lifecycle metadata, including whether archival is still pending, the final filename, and the publication outcome.

### Publication and collisions

The optional command mode overrides the configured `publish-collision-mode` for that one publication. Command `replace` maps to configuration value `replace-with-backup`.

| Mode | When a case-insensitive published name exists | When no target exists |
| --- | --- | --- |
| `fail` | Stop without changing the published file; retain the staged draft | Publish with the staged filename |
| `unique` | Publish as `_1`, `_2`, and so on | Publish with the staged filename |
| `replace` / `replace-with-backup` | Copy the current published file to `backup-directory`, then atomically replace it | Stop and retain the staged draft; use `fail` or `unique` for a new file |

Before a direct export or reviewed publication begins, BookExport takes an exclusive,
non-blocking operating-system lock on the fixed
`.bookexport-publication.lock` sentinel in the published directory. Another
BookExport writer using that destination fails immediately; a reviewed publication
fails before it creates a journal or changes a live file. The zero-content sentinel
is deliberately retained between operations because deleting and recreating its
pathname could let two processes lock different filesystem objects. Do not delete,
replace, or edit it while a server may publish.

The lock is a cooperative protocol, not a filesystem sandbox. Java file locks are
advisory on some platforms, so an editor or other process that ignores the sentinel
can still change files. Keep such tools out of the workflow directories during
publication or make them honor the same sentinel. BookExport's exact-target and
checksum revalidation remains fail-closed for detected non-cooperating changes. The
lock also does not make sharing workflow roots between Paper installations supported:
each installation has its own recovery journal, so one installation must remain the
single owner of a workflow.

Publication first selects exact live, UUID-bearing archive, and optional UUID-bearing backup filenames. It stores that plan atomically as `plugins/BookExport/transactions/<transaction-uuid>.bookexport-transaction.properties` before any backup or live mutation. The journal contains only IDs, revisions/states, timestamps, publisher identity, collision mode, basename-only filenames, byte counts, SHA-256 values, and a checksum of the workflow roots—never book pages or rendered CustomText.

The durable protocol advances through these states:

| State | Durable fact |
| --- | --- |
| `prepared` | The exact content-free plan exists; no backup or live mutation was authorized before this record. |
| `backup-created` | A replacement backup containing the exact old live bytes exists. Replacement only. |
| `live-committed` | The reviewed bytes were committed at the planned live filename. |
| `manifest-checkpointed` | The active manifest records `published-archive-pending`. |
| `archive-created` | The exact reviewed bytes exist at the planned archive filename. |
| `staged-removed` | The staged `.txt` source was removed after live/archive verification. |
| `finalized` | Final archive manifest history is durable; normal completion then deletes the temporary journal. |

Every file mutation is followed by its journal update. File contents and directory entries are forced to durable storage; state updates use compare-and-swap revisions. If a process, host, or I/O failure lands between those boundaries, the journal remains. Startup and `/bookexport admin recovery list|show` only compare the current staged, live, archive, backup, and manifest facts with recorded checksums. Readable unresolved records block the matching draft, staged name, or planned live name; unreadable records block publication globally because their scope cannot be trusted. A completed residual journal is reported informationally.

The scanner reports one of nine explicit assessments: `abandoned-before-live-commit`, `backup-created-no-live-commit`, `live-commit-needs-checkpoint`, `checkpoint-needs-archive`, `archive-needs-source-cleanup`, `archive-needs-manifest-finalize`, `completed-journal-remains`, `conflict-requires-manual-review`, or `unreadable-requires-manual-review`. Detail output also reports whether each named artifact is missing, matches the reviewed checksum, matches the pre-replacement checksum, mismatches, is ambiguous, is unreadable, or is not applicable.

Recovery inspection is intentionally passive and idempotent. BookExport never automatically replays, repairs, retries, republishes, rolls back, restores, deletes, completes archival, promotes a manifest, cleans a journal, or reloads CMI. Preserve the files and use the [troubleshooting procedure](docs/troubleshooting.md#manual-reconciliation-procedure) for manual review. This journal protects reviewed staged `/bookexport admin publish`; direct compatibility-mode exports use the cooperative publication lock but do not create manifests, archives, backups, or transaction journals.

A full CMI reload request after completed CMI publication requires both `cmi-refresh: true` and `bookexport.admin.refresh`. Always verify the result as a viewer. Recovery and direct exports never request a reload.

## Placeholders

### Filename placeholders

These internal placeholders work in `filename-format`:

| Placeholder | Value |
| --- | --- |
| `%title%` | Requested title, or signed title when no custom title is supplied |
| `%book_title%` | Signed book title, or `untitled` |
| `%author%` | Signed book author, or `unknown` |
| `%player%` | Exporting player's current name |
| `%uuid%` | Exporting player's UUID |
| `%date%` | Export date as `yyyy-MM-dd` |
| `%time%` | Export time as `HH-mm-ss` |
| `%timestamp%` | Export timestamp as `yyyyMMdd-HHmmss` |
| `%pages%` | Source page count |

Replacement is single-pass: placeholder-looking text inside a title or author is kept as literal value data rather than expanded a second time.

### Pagination placeholders

These internal placeholders work in `pagination-markup`:

| Placeholder | Value |
| --- | --- |
| `%pageNumber%` | Current 1-based source page number |
| `%pages%` | Total source page count |

BookExport does not register a PlaceholderAPI expansion and does not resolve PAPI or CMI placeholders inside book content. Text such as `%cmi_user_display_name%` is exported unchanged so CMI can resolve it for the player who views the CustomText later.
## CMI CustomText output

With the packaged defaults, a three-page book becomes:

```text
<AutoPage>
Minecraft page 1
<NextPage>
Minecraft page 2
<NextPage>
Minecraft page 3
```

Important behavior:

- `<NextPage>` is never generated before source page 1.
- The controlled first line prevents book content from accidentally becoming CMI's first-line directive.
- Filenames are lowercase by default because CMI treats CustomText names case-insensitively.
- Draft writes and direct-mode exports use unique names; publication uses the selected collision policy.
- Run `/cmi reload` after publishing or directly exporting a CustomText file.
- CMI markup in the original book remains active by design. Restrict export and publication permissions accordingly.

The format follows the official [CMI CustomText documentation](https://www.zrips.net/cmi/custom-text/).

## Minecraft book limits and fidelity

Paper 26.4.1 exposes writable books with up to 100 pages and up to 1,024 Java UTF-16 code units per editable page. Signed titles are limited to 32 characters. Visible page capacity is not a fixed character count: it depends on glyph width, formatting, wrapping, and line breaks.

BookExport therefore:

- does not reflow, shorten, or merge valid source pages;
- preserves explicit newlines, blank lines, Unicode, and page order;
- reads written-book pages through modern Adventure components;
- serializes visible text, colors, and decorations into the selected text profile;
- cannot represent hover events, click events, insertion events, selectors, or other interactive component behavior in a plain `.txt` file;
- reports raw page and UTF-16 unit statistics through `/bookexport debug book`.

## Configuration

The [complete configuration reference](docs/configuration.md) includes strict
approval and command parsing, limits, language, restricted markup, CMI header
directives and page labels, blank-page handling, private JSON, manual retention
and optional refresh. New controls are opt-in. The [sample](examples/reviewed.yml)
uses a private destination and leaves CMI refresh off.

| Key | Default | Meaning |
| --- | --- | --- |
| `config-version` | `3` | Configuration schema marker; older version 2 files receive direct compatibility behavior |
| `workflow-mode` | `staged` | `staged` for review-first normal exports or `direct` for immediate unique publication |
| `staging-directory` | `staging` | Draft directory |
| `archive-directory` | `archive` | Timestamped successfully published draft history |
| `backup-directory` | `backups` | Timestamped pre-replacement history |
| `exported-books-directory` | `~/plugins/CMI/CustomText/` | Published destination; existing key retained for compatibility |
| `publish-collision-mode` | `fail` | Default publication mode: `fail`, `unique`, or `replace-with-backup`; `replace` is accepted as an alias for the replacement mode |
| `filename-format` | `%title%` | Filename template before sanitation |
| `lowercase-filenames` | `true` | Avoid CMI name collisions on case-sensitive filesystems |
| `maximum-filename-length` | `96` | Maximum final base length in code points, clamped to 16-160; filesystem byte safety may shorten it |
| `pagination` | `true` | Preserve page boundaries with a marker |
| `pagination-markup` | `<NextPage>` | Marker written between pages |
| `pagination-on-first-page` | `false` | Also write the marker before page 1; leave false for CMI |
| `cmi-document-header` | `<AutoPage>` | Controlled first line in `cmi` mode |
| `book-meta` | `false` | Add title, author, exporter, time, page, and UTF-16 unit metadata |
| `color-code-handling` | `cmi` | `vanilla`, `legacy`, `strip`, `cmi`, `mini`, `plain` or `markdown` |
| `list-page-size` | `10` | Filenames shown per list page, clamped to 1-50 |
| `debug-logging` | `false` | Add content-free stage/direct-export statistics; review and publication audit metadata is logged independently |

The current config version remains 3. Optional `strict-commands` and `strict-approval` default to false. Set `cooldown-seconds`, `max-export-bytes`, `max-files` or `max-storage-bytes` to a positive integer to enable a limit. Set `language` to `en` or `nl` and customize individual author labels through `messages`. See [configuration](docs/configuration.md) for admission rules and examples.

### Path resolution and validation

- `staging` becomes `plugins/BookExport/staging/`.
- `~/plugins/CMI/CustomText/` starts at the Paper server root.
- An absolute path is used as configured.
- A relative path containing `..` may not escape `plugins/BookExport/`.
- Staging, published, archive, backup, and the fixed `plugins/BookExport/transactions/` directory must all be writable and resolve to distinct, non-overlapping locations.
- Workflow directories may not be symbolic links. Staged publication candidates must be direct, regular, non-symbolic-link `.txt` files.
- A managed manifest is a direct sibling of its staged `.txt`; BookExport does not follow a manifest symbolic link or accept a sidecar associated with another path.
- Manifest and creation-marker associations are resolved case-insensitively, and ambiguous case variants fail closed on case-sensitive filesystems.
- Startup fails safely when a workflow or transaction directory cannot be created, validated, or written. If transaction storage later becomes missing or unreadable, reviewed publication blocks rather than falling back to an unjournaled write.
- A rejected reload leaves the previous validated runtime settings active.

### Migrating a version 2 configuration

Version 2 is supported as a compatibility state, not silently upgraded:

- The existing file loads without being rewritten.
- Normal `/bookexport`, `/bookexport export`, and legacy-title routes retain direct publication behavior.
- Existing exports are not moved.
- `/bookexport stage [--offhand] [title]` is available and always stages.
- Published listing remains the default list behavior.

To opt in to config version 3:

1. Back up `plugins/BookExport/config.yml` and any existing BookExport/CMI text files.
2. Add `workflow-mode`, the three workflow directory keys, and `publish-collision-mode` using the packaged config as a reference.
3. Confirm the staging, published, archive, backup, and fixed transaction paths are distinct and do not contain one another.
4. Set `config-version: 3` last.
5. Restart Paper, or run `/bookexport admin reload` if only valid BookExport settings changed.
6. Confirm `/bookexport admin status` and `/bookexport debug workflow` show staged mode, five writable directories, and a clear recovery journal.
7. Stage and publish a disposable test book before migrating production authoring.

A config version newer than this build supports is rejected instead of being guessed at.

## Color profiles

| Mode | Result |
| --- | --- |
| `vanilla` | Keep valid and literal section-sign sequences unchanged |
| `legacy` | Convert valid section-sign colors/decorations to ampersand form |
| `strip` | Remove valid colors, decorations, and resets; preserve malformed/literal section signs |
| `cmi` | Convert colors to `{#RRGGBB}` and decorations/resets to `&` codes |
| `mini` | Serialize signed colors and decorations with Adventure and escape player-entered tags |
| `plain` | Produce plain visible text without the default CMI separators |
| `markdown` | Retain signed bold, italic and strikethrough, escaping Markdown punctuation |

Hex input is validated before conversion. Malformed sequences are treated as text rather than blindly consuming nearby characters.

## Filename and collision behavior

- Unicode letters and digits are retained and normalized with Unicode NFKC.
- Path separators, control characters, and unsafe filesystem punctuation are removed.
- Whitespace becomes a single underscore.
- Windows reserved device names are prefixed safely.
- The configured length limit, including collision suffixes, is applied by Unicode code point.
- Each generated filename fits within 255 UTF-8 bytes, including `.txt`, any collision suffix and the longest applicable companion suffix. Archived drafts also retain the full transaction UUID. Existing filenames are left in place.
- CMI filenames are lowercase by default.
- Existing names are checked case-insensitively.
- Draft and direct writes are fully written to a temporary file before a no-replace move and receive `_1`, `_2`, and later suffixes when needed.
- Staged publication uses its explicit or configured collision mode; only `replace` may modify an existing target, and it first creates a timestamped backup.

## Security and privacy

- The administration parent excludes replace, discard, prune, CMI refresh and both markup exceptions. Check [effective child permissions](docs/permissions.md) after changing roles.
- With `component-sidecar` enabled, hidden JSON in staging can include page text, click commands and hover data. Never publish or attach it to a support report.
- Retention moves verified copies out of active use. It consumes disk. Keep hidden revision links, receipts, backups and complete chains together. Follow the [recovery procedure](docs/operations.md#retention-procedure) if a move is interrupted.

- `servers/`, build output, caches, logs, IDE files, and local OS metadata are excluded by `.gitignore`.
- Debug output reports sizes and selected validated settings, never page text, server secrets, or the full configuration file.
- Manifests and server-log audit records contain metadata and SHA-256 values, never book pages or the rendered CustomText body.
- Transaction journals and recovery objects/output are also content-free. They use basename-only workflow filenames and never store or display absolute paths through the recovery permission.
- Manifest metadata includes player names, UUIDs, the signed book author, filenames, and timestamps. Treat sidecars as private staff records even though they contain no page content.
- Admin status, review/history/recovery output, and scoped lists can expose filesystem paths, private filenames, actors, timestamps, or checksums and are OP-only by default. Ordinary status shows only aggregate recovery health; detailed transaction metadata requires `bookexport.admin.recovery`.
- Staged-filename tab completion requires the relevant review, approval, or publication permission together with staged-list permission, so action-only users cannot enumerate private draft names.
- Book metadata can include player name, author, export time, and size statistics when configured. Filename templates can separately include the player's UUID.
- Staging creates a review boundary; it does not make author content safe. CMI actions, placeholders, or reserved directives can become active after publication.
- Normal Publish suggestions include explicit `fail`. Verified restores require backed-up replacement.
- Review is read-only; Approve, Changes, and Publish are confirmation-oriented suggested commands. An approval is tied to one exact checksum.
- A corrupt managed sidecar fails closed instead of being downgraded to an untracked legacy draft.
- Invalid active sidecars cannot suppress unrelated valid history records; they remain blocked from every direct or mutating draft operation and are counted by status health.
- Replacement requires an independent permission, always creates a backup, and is excluded from both master nodes.
- Publication rejects path traversal, symlink candidates, ambiguous case-insensitive matches, and non-regular files.
- Recovery list/show and startup scanning are read-only and never provide a mutating click action or invoke CMI.

## Building and testing

See [local testing](docs/local-testing.md) to check worktree numbers, run both
offline Paper tests or generate disposable books.

Run the canonical build from the project root. Preserve any previous release files and checksums outside `build/` first.

```bash
./gradlew clean build --warning-mode all
```

The wrapper resolves `/usr/libexec/java_home -F -v 25` and `/usr/libexec/java_home -F -v 27` on every macOS invocation. Override the installed locations with `BOOKEXPORT_BUILD_JAVA_HOME` and `BOOKEXPORT_TEST_JAVA_HOME` when necessary. Both must identify complete Oracle JDKs of the stated majors. Gradle and Javadoc use Oracle JDK 25. The main and test compilers use `--release 25`. JUnit and local Paper instances run on Oracle JDK 27. Gradle toolchain auto-detection and downloads stay disabled. Set `BOOKEXPORT_TEST_TMPDIR` to a private, writable case-sensitive directory for the two case-variant manifest tests on macOS.

The Gradle wrapper pins its distribution checksum. Dependency verification is strict for artifacts and metadata. Use `./gradlew resolveVerifiedDependencies --offline` to check a populated cache. Review checksum changes separately against trusted artifacts and the Paperclip API entry. Never turn verification off for a build. The current test framework is JUnit 6.1.3. The Paper-aligned Adventure version is 5.2.0.

### Permanent build numbering

- Before **every plugin compile**, including a fix, failed attempt, or deliberate recompile, allocate the next unused number above all known attempted, packaged, delivered and deployed builds. Check other worktrees, archives and verification records first. Reconcile higher external evidence into `gradle/build-number.txt` before invoking Gradle and serialize builds across checkouts.
- The tracked counter stores the highest consumed number. The `compileJava` task reserves the next number before the compiler runs, including a local attempt marker outside the clean directory. If a requested build fails before the hook runs, retire that number manually in the counter before retrying. Never decrement it or fill gaps.
- The successful compilation supplies the number for `1MB-BookExport-v<version>-<build>-j<java>-<minecraft>.jar`, the manifest and `build-info.properties`. Use at least three digits. `plugin.yml` retains the semantic version. Never relabel a previous JAR or use a commit count.
- Testing or inspecting unchanged artifacts consumes no number. A normal `./gradlew test` can trigger compilation when inputs have changed. `./gradlew verifyReleaseMetadata` checks retained JARs, checksums and current docs without building. `./gradlew verifyPaperFixtures` checks the supplied `BOOKEXPORT_PAPER_90_JAR` and `BOOKEXPORT_PAPER_91_JAR` files and their API pins without starting Paper.
- The canonical build checks each new candidate, writes `build/libs/SHA256SUMS` and checks documentation for the last accepted release. After both isolated server runs, update `gradle/release.properties`, release documentation, the changelog and `docs/verification/` together. Verify the retained bytes again. Keep historical records and licensed test material separate.

### Build 036 verification

The maintained server is Paper 26.4.1 BETA build 91 (`paper-26.4.1-91.jar`) with SHA-256
`c96f71504de828fc0faa5999668722d7b9c895959880eb29661a35916200ca8f`.
The compatibility build 90 server SHA-256 is
`4fe63c65668d856c61fb827bdeaaad4388b3ef42a5ee7be0b49bf7aebe0dc52d`.

The main artifact has SHA-256 `8eba1157b0dc8693c23c8dfca592ca1890031e92a075def05ef3732ef4ed76d5`.

All 365 JUnit tests and seven local tooling and documentation checks passed with no skips. The Paper runs covered 22 scenarios and four additional standalone starts. Standalone and CMI-integrated runs on both Paper builds passed gameplay, shutdown and restart checks. The [full verification record](docs/verification/build-036.md) covers the exact dependencies, refusal and recovery tests, and remaining limitations. Earlier evidence stays under [release verification](docs/verification/).

For runtime validation, use the [beta tester checklist](https://github.com/mrfdev/1MB-CMI-BookExport/blob/master/checklist-bookexport.md). The [feature backlog](https://github.com/mrfdev/1MB-CMI-BookExport/blob/master/feature-improvements-bookexport.md) covers proposed work. Both files stay in the source repository outside the central player-documentation namespace.

## Troubleshooting

### Paper says the plugin was built for a newer Java version

Paper 26.4.1 requires Java 25 or newer. Confirm `java -version` for the process that starts Paper.

### BookExport does not load on an older server

This release declares `api-version: 26.4.1` intentionally. Older servers are unsupported.

### The writable book will not export without a title

Writable books have no signed title. Use `/bookexport stage <title>` or `/bookexport export <title>` and grant `bookexport.export.custom-title`.

### The command says staged, but the CMI text does not appear

Staging does not change the published directory. Review `/bookexport list staged`, inspect `/bookexport admin review <file>`, approve the reviewed bytes when appropriate, publish the draft, confirm `/bookexport list published`, then run `/cmi reload`.

### An unreviewed or legacy draft published without `/bookexport admin approve`

This is the default compatibility policy. Set `strict-approval: true` to require a decision. With the default policy, explicit approval is optional for an unchanged `unreviewed` managed draft or an older untracked `.txt`. BookExport records the publisher as the implicit approving actor and stores the exact published checksum in the review decision.

### Publication says the managed draft changed

The current `.txt` bytes no longer match the checksum that defines the draft's review state. The draft was kept. Inspect it again with `/bookexport admin review <file>`, then run `/bookexport admin approve <file>` to approve the current bytes or restore the reviewed version.

### Publication says the manifest is corrupt

BookExport fails closed for a managed sidecar and does not pretend it is a legacy draft. Restore or repair `<draft>.bookexport-manifest.properties`, verify it with the review command, and approve the current draft before retrying. Do not delete the sidecar merely to bypass its recorded integrity state.

### A staged draft reports incomplete creation

BookExport found `<draft>.bookexport-creating`, which means the server or filesystem operation stopped after reserving a native draft name but before completing its manifest pair. Do not publish or delete the marker as a bypass. Preserve the text, marker, manifests and any revision links. Follow the [interrupted revision guidance](docs/troubleshooting.md#an-interrupted-revision-has-no-verified-successor) before attempting recovery.

### A staged row says changes requested

A reviewer used `/bookexport admin changes <file>`. Review the revised `.txt`, then explicitly approve its current bytes before publication.

### I need the result of an older publication

Run `/bookexport admin history [page]`, copy the stable manifest UUID, and use `/bookexport admin history show <manifest-id>`. The record reports final filename, checksum, actor, collision mode, archive, backup, and outcome without displaying content.

### This upgraded server still exports directly

An existing config version 2 deliberately uses direct compatibility mode. BookExport does not rewrite it. Follow the version 2 migration procedure to opt in to staged mode.

### Publication reports a collision

The default `fail` policy protects the current live text. Review both files, then publish with `unique` or ask an administrator with the separate replacement permission to use `replace`.

### Replace is denied even with `bookexport.admin`

This is intentional. Grant `bookexport.admin.replace` separately. Replacement also fails when no published target exists; use `fail` or `unique` to create a new text.

### Publication succeeded with an archive warning

The published file is already live. Do not retry. Run `/bookexport admin recovery list`, inspect the matching complete UUID with `recovery show`, preserve the staged/live/archive/backup/manifests/journal set, and follow the checksum-based manual reconciliation procedure. BookExport performs no automatic repair or CMI reload.

### Startup reports unresolved or unreadable recovery journals

Startup reports only aggregate counts. Use `/bookexport admin recovery list` with the dedicated recovery permission, then `show <complete-transaction-uuid>` for content-free state, filenames, counts, checksums, and artifact observations. A readable record blocks its affected draft/staged/live names; an unreadable record blocks all reviewed publication because its scope cannot be trusted. Repeated startup/status/list/show scans are read-only and do not advance or clean a journal.

### A filename gained `_1`

A case-insensitive equivalent already exists. Draft and direct exports always choose a unique name; `unique` publication does the same.

### The CMI text still does not appear after publication

Confirm `/bookexport list published`, run `/bookexport debug cmi`, then run `/cmi reload` before `/cmi ctext <name> <player>`.

### CMI shows an unexpected extra page

The generated separator is correct. Check whether the original book itself contains a line equal to `<NextPage>` or other intentional CMI markup.

### Reload was rejected

Read the server log and correct the invalid path or value. Confirm all four configurable workflow directories and the fixed transaction directory are distinct and non-overlapping. The previous validated runtime settings remain active.

## Source and license

- Player documentation: [docs.1moreblock.com/custom-server-plugins/bookexport/](https://docs.1moreblock.com/custom-server-plugins/bookexport/)
- Source: [mrfdev/1MB-CMI-BookExport](https://github.com/mrfdev/1MB-CMI-BookExport)
- Author: **mrfloris**
- License: use at your own risk; no warranty. Credit is appreciated.
