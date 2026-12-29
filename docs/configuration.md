# BookExport Configuration

BookExport reads `plugins/BookExport/config.yml`. A fresh installation copies the
packaged version 3 configuration on first start. Existing configuration files are
loaded as written: BookExport supplies defaults for missing settings at runtime,
but it does not rewrite or silently migrate the file.

Configuration affects future operations. Reloading a path, filename, renderer, or
workflow setting does not move, rename, rerender, or delete files that already
exist.

## Settings

| Key | Packaged default | Accepted values and exact behavior |
| --- | --- | --- |
| `config-version` | `3` | Positive schema number. Version 3 is current. In a nonempty file a missing key is treated as version 1, and any positive version below 3 enters direct compatibility mode. A value above 3 or below 1 is rejected. |
| `workflow-mode` | `staged` | `staged` or `direct` for version 3. In `staged`, normal exports create drafts. In `direct`, normal exports write immediately to the published directory. `/bookexport stage` always stages. Older compatibility configurations always run in `direct`, regardless of this key. |
| `strict-approval` | `false` | Require an explicit approval of the current staged bytes, including legacy drafts. |
| `strict-commands` | `false` | Reject unknown top-level words instead of using them as legacy export titles. |
| `cooldown-seconds` | `0` | Minimum time between successful saves by the same server UUID. |
| `max-export-bytes` | `0` | Maximum combined UTF-8 bytes per submission, including the optional JSON. Also applies to restored text and staged publication. |
| `max-files` | `0` | Maximum combined active text and component file count across staging, published, archive and backup directories. |
| `max-storage-bytes` | `0` | Maximum combined active text and component bytes across those four directories. |
| `language` | `en` | Select English (`en`) or Dutch (`nl`) for author labels, staff diagnostics and command errors. |
| `messages` | No overrides | Replace selected labels with plain text. |
| `restrict-markup` | `false` | Require independent author grants for possible CMI tags and placeholder syntax. |
| `escape-cmi-tags` | `false` | In CMI mode replace literal angle brackets in pages and metadata with `＜` and `＞`. Generated controls remain functional. |
| `cmi-directives` | Unset | Optional list of distinct first-line directives. Overrides `cmi-document-header`. |
| `cmi-page-label` | Empty | Add a label on the line after each generated page break. |
| `trim-trailing-page-lines` | `false` | Remove trailing CR and LF characters from each rendered page before adding the output newline. |
| `empty-page-text` | Empty | Fill empty pages without changing their order or page count. |
| `component-sidecar` | `false` | Store sensitive source components privately for new staged books and revisions. |
| `retention-days` | `0` | Zero disables pruning. 1–36500 sets the minimum publication age in days for an explicit prune. |
| `cmi-refresh` | `false` | Permit an authorized publisher to request a full CMI reload on completed CMI publication. |
| `staging-directory` | `staging` | Directory for staged `.txt` drafts and their manifest sidecars. |
| `archive-directory` | `archive` | Directory for timestamped copies of successfully published drafts and finalized manifest history. |
| `backup-directory` | `backups` | Directory for timestamped copies made before a `replace` publication. |
| `exported-books-directory` | `~/plugins/CMI/CustomText/` | Published destination. The older key name is retained for compatibility. |
| `publish-collision-mode` | `fail` | `fail`, `unique`, or `replace-with-backup`; `replace` is also accepted as an alias for `replace-with-backup`. This is used only when `/bookexport admin publish` omits a mode. Prefer the canonical `replace-with-backup` value in configuration. |
| `filename-format` | `%title%` | Template used before filename normalization and safety filtering. A null, blank, or missing value falls back to `%title%`. |
| `lowercase-filenames` | `true` | Lowercase generated filenames. This is recommended because CMI CustomText names are treated case-insensitively. |
| `maximum-filename-length` | `96` | Maximum filename base length in Unicode code points, before `.txt`. Values are clamped to `16`–`160` with a warning. Each component has a 255-byte UTF-8 budget including `.txt`. Staged and archived names reserve the longest companion suffix. Collision counters and the archive UUID are preserved when shortening a base. |
| `pagination` | `true` | When enabled, insert `pagination-markup` at page boundaries. When disabled, separate later Minecraft pages with one blank line instead. |
| `pagination-markup` | `<NextPage>` | Marker inserted between pages. `%pageNumber%` and `%pages%` are replaced for each boundary. A null, blank, or missing value falls back to `<NextPage>`. |
| `pagination-on-first-page` | `false` | Also insert `pagination-markup` before page 1. Keep this `false` for normal CMI output; enable it only when the configured markup is a visible page heading rather than CMI's separator. |
| `cmi-document-header` | `<AutoPage>` | Controlled first line emitted only in `cmi` color mode. A blank value in `cmi` mode is replaced with `<AutoPage>` and logged as a warning. |
| `book-meta` | `false` | Add title, author, exporting player, ISO local export time, page count, and UTF-16 unit count before the book pages. |
| `color-code-handling` | `cmi` | `vanilla`, `legacy`, `strip`, `cmi`, `mini`, `plain` or `markdown`. An unknown value falls back to `cmi` with a warning. |
| `list-page-size` | `10` | Number of entries per file list, inbox, personal draft, publication history or recovery page. Values are clamped to `1`–`50` with a warning. |
| `debug-logging` | `false` | Add content-free stage/direct-export statistics such as filename, actor, counts, and manifest ID. Review and publication audit metadata is logged independently. BookExport never logs book pages. |

### Workflow modes

| Operation | `staged` mode | `direct` mode |
| --- | --- | --- |
| `/bookexport` or `/bookexport export [title]` | Writes a unique managed draft to `staging-directory` | Writes a unique `.txt` directly to `exported-books-directory` |
| `/bookexport stage [title]` | Writes a unique managed draft | Writes a unique managed draft |
| `/bookexport preview [title]` | Previews staging without saving | Previews staging without saving |
| `/bookexport revise <staged-file>` | Creates a new linked draft | Creates a new linked draft |
| Review, approval, archive, and replacement backup | Available for staged drafts | Available for drafts in `staging-directory`, including those created with the explicit `stage` route |

A direct export does not create a draft manifest, archive, or replacement backup.
It also does not create a publication transaction journal. Direct mode is retained
for existing installations, but `staged` is the safer authoring default.

### Review and command policy

For authors who should only submit drafts, grant [stage-only access](permissions.md)
even on a direct server. `strict-approval` applies to staged publication. In
direct mode, normal exports bypass that review. The default policy permits
implicit publisher approval for unchanged unreviewed and legacy drafts.
Restores always require explicit approval and backed-up replacement.
Superseded drafts cannot be approved or published.

Enable `strict-commands` to prevent typos from creating files. Use
`/bookexport stage My Guide` or `/bookexport export My Guide` for custom
titles. These explicit routes also work when a title begins with a command
word such as `mine`.

### Cooldown and space limits

Each numeric limit takes a nonnegative integer. Zero disables that limit.
Player cooldowns apply to successful staging, revision, direct export and
restore saves. Preview and publication have no cooldown. Restarting or
successfully reloading BookExport clears the in-memory cooldowns.

The shared limits count regular `.txt` files directly inside the four workflow
directories, including existing CMI texts and superseded drafts. Each private
`.bookexport-components-<id>.json` in staging also counts as one file and
contributes its bytes. Limits exclude nested retained directories, manifests,
revision links, journals and locks. A staged publication needs room for one more
text file and its bytes after archiving and staged cleanup. The individual
byte limit also applies to a staged file edited outside the game. Allow extra
disk space for temporary copies, backups and interrupted operations. Hitting
a limit never prunes old files.

### Author-facing labels

Select a language and override individual labels as needed. For example,
these settings use Dutch labels and customize the review message.

```yaml
language: nl
messages:
  waiting: "Een medewerker bekijkt je concept."
  copy: "Bestandsnaam kopiëren"
```

Accepted labels are `staged`, `waiting`, `copy`, `details`, `mine`, `revise`,
`empty`, `preview`, `stage`, `title`, `signed`, `pages`, `bytes`, `direct`,
`review`, `approved`, `changes`, `changed` and `superseded`. Each override must
be a nonblank string of up to 160 UTF-16 units without control characters.
These labels use literal text. Dutch also covers status and diagnostic headings,
permission refusals, syntax hints and review errors. Commands, filenames and
identifiers stay unchanged. Technical details can fall back to English.

### Publication collision modes

| Mode | Existing case-insensitive target | No existing target |
| --- | --- | --- |
| `fail` | Stops and keeps the draft | Publishes with the staged filename |
| `unique` | Publishes with `_1`, `_2`, or the next available suffix | Publishes with the staged filename |
| `replace-with-backup` | Creates and verifies a timestamped backup, then atomically replaces the target | Stops and keeps the draft; use `fail` or `unique` to create a new file |

`replace` is accepted as an alias for `replace-with-backup`, including in
configuration, but `replace-with-backup` is the canonical value. Replacement also
requires `bookexport.admin.replace`. That permission is
not included in either BookExport master permission.

## Filename placeholders

`filename-format` supports these single-pass replacements:

| Placeholder | Value |
| --- | --- |
| `%title%` | Requested custom title, otherwise the signed book title |
| `%book_title%` | Signed book title, otherwise `untitled` |
| `%author%` | Signed book author, otherwise `unknown` |
| `%player%` | Exporting player's current name |
| `%uuid%` | Exporting player's UUID |
| `%date%` | Export date in `yyyy-MM-dd` form |
| `%time%` | Export time in `HH-mm-ss` form |
| `%timestamp%` | Export timestamp in `yyyyMMdd-HHmmss` form |
| `%pages%` | Number of source pages |

Placeholder-looking text inside a replacement value is kept literally; it is not
expanded a second time. Generated names are normalized with Unicode NFKC. Letters,
digits, hyphens, and dots are retained. Runs of whitespace and underscores become
a single `_`. Path separators, control characters, and unsafe punctuation are
removed. Unsafe edge punctuation and Windows device names are handled before
`.txt` is added. Existing names are checked case-insensitively.

## Color and page output

| Mode | Output |
| --- | --- |
| `vanilla` | Keep valid section-sign formatting codes |
| `legacy` | Convert valid section-sign colors and decorations to ampersand codes |
| `strip` | Remove valid colors, decorations, and resets while preserving malformed literal sequences |
| `cmi` | Convert colors to `{#RRGGBB}`, decorations and resets to ampersand codes, and emit `cmi-document-header` first |
| `mini` | Serialize signed colors and decorations from Adventure. Encode literal player tags as text. Click, insertion and hover actions are omitted. |
| `plain` | Use Adventure plain text for signed pages and strip valid formatting codes. |
| `markdown` | Escape literal Markdown punctuation and retain signed bold, italic and strikethrough. Files keep the `.txt` extension. |

For `plain` and `markdown`, the default `<NextPage>` marker becomes a blank line. A custom pagination template still works. Choose a private published directory when exporting documents outside CMI.

### Optional CMI and page settings

```yaml
cmi-directives: [AutoPage, Hidden, ReqPermission]
cmi-page-label: "Page %pageNumber% of %pages%"
empty-page-text: "Blank page"
trim-trailing-page-lines: true
escape-cmi-tags: true
restrict-markup: true
```

The directive list accepts `AutoPage`, `AutoAlias`, `Hidden` and `ReqPermission` with exact spelling, once each. Verify aliases and permissions in CMI before enabling them. Page labels require CMI mode, `<AutoPage>` in the header, pagination enabled, `<NextPage>` between pages and `pagination-on-first-page: false`. Labels and empty-page text allow up to 80 UTF-16 units of letters, marks, digits, spaces and simple punctuation. Only labels accept `%pageNumber%` and `%pages%`.

With restricted markup, a less-than sign or `img:` requires `bookexport.export.cmi-markup`. A percent sign or opening square bracket requires `bookexport.export.placeholder-markup`. These checks cover source pages and any enabled title and author metadata before rendering. Literal punctuation can trigger them. The escape setting only changes angle brackets in CMI output. It does not neutralize placeholders, filenames or edits made by hand. Continue reviewing staged text privately.

See the [reviewed sample](../examples/reviewed.yml), [retention procedure](operations.md#retention-procedure) and [CMI refresh rules](integrations.md#cmi-refresh).

With the packaged CMI settings, `<AutoPage>` is the first line and `<NextPage>` is
written only between Minecraft pages. BookExport does not reflow or truncate page
text. Setting `pagination-on-first-page: true` with `<NextPage>` creates a separator
before the first source page and is normally incorrect for CMI.

## Directory resolution and validation

- A relative value such as `staging` resolves below `plugins/BookExport/`.
- A value beginning with `~/` resolves from the Paper server root.
- An absolute path is used as configured. Only trusted administrators should edit
  directory settings.
- Relative and server-root-relative paths may not escape their containment root or
  traverse symbolic-link components. The final workflow directory itself may not
  be a symbolic link.
- Missing directories are created. Each is tested with a temporary writable probe
  and canonicalized before use.
- Staging, published, archive, backup, and the fixed internal `transactions`
  directory must be distinct. They may not be equal, nested inside one another,
  or contain one another. `transactions` is not configurable and remains below
  `plugins/BookExport/`.
- Staged publication accepts only a direct, regular, non-symbolic-link `.txt` file.
  Case-ambiguous filenames and manifest associations fail closed.
- Direct and reviewed publication retain a fixed `.bookexport-publication.lock`
  sentinel in the published directory. It is internal, contains no book content,
  is not a CustomText `.txt` file, and must not be deleted or replaced while a
  BookExport process may publish.

An invalid path disables BookExport during startup. An invalid reload is rejected
without replacing the previous validated runtime settings.

## Reload behavior

After editing `config.yml`, check the candidate before applying it.

```text
/bookexport admin validate
/bookexport admin reload
```

Validation checks YAML, policy, workflow paths and access to their nearest
existing parent. It creates no folders or probe files and leaves current
settings active. Reload performs final creation and write tests.

An empty, malformed or symbolic-link configuration is rejected. Only startup creates
a missing file. A missing file during reload leaves the running settings intact.

The worker rereads YAML into a new configuration object, applies packaged defaults,
validates every value, all four configurable workflow directories, and the fixed
transaction directory. The server thread installs the new workflow only after validation succeeds. Commands still waiting under the old settings must be issued again. Successful reload clears the recorded
last failure. Invalid YAML, unsupported schema values, invalid workflow or collision
values, unsafe or overlapping paths, and unwritable directories reject the candidate;
the last working settings stay active and the failure is recorded for diagnostics.
An unknown `color-code-handling` value instead warns and falls back to `cmi`.

This command reloads only BookExport's `config.yml`. It does not reload Paper,
`plugin.yml`, permissions, CMI, or existing files. Use a clean Paper restart for a
JAR update. The default CMI refresh policy is manual. Check the [refresh rules](integrations.md#cmi-refresh) before reloading CMI.

## Migrating a version 2 configuration

Version 2 is a deliberate compatibility state:

- BookExport does not rewrite the file.
- Normal exports continue to publish directly.
- Existing exports are not moved.
- `/bookexport stage [title]` is still available.
- Published files remain the default list scope.

To adopt the version 3 staged workflow:

1. Stop authoring activity and back up `plugins/BookExport/config.yml`, the
   BookExport data directory, and the configured published directory.
2. Add `workflow-mode`, `staging-directory`, `archive-directory`,
   `backup-directory`, and `publish-collision-mode`, using the defaults above as a
   safe starting point.
3. Confirm all four configured workflow directories and BookExport's fixed
   `transactions` directory are writable, distinct, and non-overlapping.
4. Set `config-version: 3` last.
5. Restart Paper, or use `/bookexport admin reload` when only valid configuration
   values changed.
6. Confirm `/bookexport admin status` and `/bookexport debug workflow` report
   configuration version 3, compatibility mode `false`, workflow `staged`, writable
   directories, and a clear recovery journal.
7. Stage, review, approve, publish, and inspect a disposable test book before using
   the workflow for production text.

BookExport intentionally does not move old direct exports into staging or synthesize
manifest history for them.

## Persistent files and retention

The default layout is:

```text
plugins/
  BookExport/
    config.yml
    staging/
      <draft>.txt
      <draft>.txt.bookexport-manifest.properties
      <draft>.txt.bookexport-creating       # transient; present after an interrupted stage
      .bookexport-revision-<previous-draft-uuid>.link
    archive/
      <timestamp>_published_<draft>_<transaction-uuid>.txt
      <timestamp>_published_<draft>_<transaction-uuid>.txt.bookexport-manifest.properties
    backups/
      <timestamp>_backup_<published>_<transaction-uuid>.txt
    transactions/
      <transaction-uuid>.bookexport-transaction.properties # present only while incomplete/residual
  CMI/
    CustomText/
      <published>.txt
      .bookexport-publication.lock         # retained between writes
```

Managed manifest sidecars contain IDs, actors, timestamps, filenames, page/unit/byte
counts, checksums, review decisions, and publication outcomes. They do not contain
book pages. They can contain player names, UUIDs, signed-book author names, and
private filenames, so treat them as staff data.

Keep the hidden revision links with staging, including after publishing a
successor. They preserve previous and next IDs, timestamps and size changes
without page content. The old draft and review remain intact. Removing a link
can break revision history and the block on publishing a superseded draft.

BookExport uses files and has no automatic cleanup. Active drafts and finalized
publications remain available until deliberately moved. An optional private
component copy stays in staging even after publication. Pending checkpoints and
linked revisions are protected. Back up hidden files and retained directories.
Follow the [retention procedure](operations.md#retention-procedure) before
discarding a native draft or pruning a finalized publication bundle.

Before a reviewed staged publication can mutate a backup or live file, BookExport
atomically stores a content-free transaction record. It contains IDs, state and
revision, timestamps, publisher identity, collision mode, basename-only intended,
staged, published, archive, and optional backup filenames, byte counts, SHA-256
values, and a checksum of the configured workflow roots. It never contains book
pages or rendered CustomText. Normal finalization records `finalized` and removes
the temporary journal; an interrupted or uncertain operation leaves it for
read-only startup and command inspection. Back up `transactions/` together with
staging, archive, backups, and the configured published directory as one recovery
set.

Prune only under an administrator-controlled retention policy after taking a backup
and confirming no publication is active. Keep an archived `.txt` and its matching
manifest sidecar together; deleting one makes the content or audit history incomplete.
Do not delete an active or archive-pending manifest or a residual transaction merely
to bypass an integrity failure. Recovery list/show commands do not mutate files,
and there is no in-game journal retry, repair, rollback or cleanup command.
