# Permissions

BookExport registers every permission in `plugin.yml` and relies on normal Bukkit
permission inheritance. Permission providers such as LuckPerms can grant narrow
roles or explicitly deny a child permission.

`bookexport.info` and `bookexport.help` default to everyone. Normal export and
administration default to operators. Stage-only access, markup exceptions, replacement, retention and CMI refresh default to false.

**For authors who always need review**, grant `bookexport.stage` and, for books
and quills, `bookexport.export.custom-title`. Check that they do not inherit
`bookexport.export` through another role, the admin node or a legacy alias.
In direct mode, normal export can write to the published directory immediately.

Use a verified server UUID for every LuckPerms user grant or removal. For online
players use their current server UUID. For offline players require a unique match
in trusted local records, preserving any Floodgate prefix. Never substitute a
nickname or infer a UUID from the name.

## Current Permissions

| Permission | Default | Purpose |
| --- | --- | --- |
| `bookexport.admin` | Operator | Grant ordinary export, review, publication, listing, recovery inspection, reload and diagnostic permissions. See the exclusions below. |
| `bookexport.stage` | False | Allow `stage`, `preview`, `mine` and `revise`. This grant alone cannot export directly. |
| `bookexport.export` | Operator | Allow the four author actions plus normal exports, including immediate publication in direct mode. |
| `bookexport.export.custom-title` | Operator | Supply a book-and-quill title or override a signed book title. |
| `bookexport.info` | Everyone | Use `/bookexport info` and its `/bookexport version` alias. |
| `bookexport.help` | Everyone | Use `/bookexport help` and `/bookexport ?`. |
| `bookexport.admin.status` | Operator | View validated settings, workflow paths and health, audit counts, and the last failure. |
| `bookexport.admin.list` | Operator | List published text filenames. |
| `bookexport.admin.list.staged` | Operator | List all staged filenames, use the filtered inbox and see permitted actions. |
| `bookexport.admin.list.archive` | Operator | List archived published-draft filenames. |
| `bookexport.admin.list.backups` | Operator | List replacement backup filenames. |
| `bookexport.admin.review` | Operator | View draft metadata, integrity, markup warnings and revision history without page content. |
| `bookexport.admin.approve` | Operator | Approve a draft's current bytes or record a changes-requested decision. |
| `bookexport.admin.publish` | Operator | Preview and publish drafts using `fail` or `unique`. |
| `bookexport.admin.replace` | False | Combined with publish, allow replacement preview, staging a restore, and replacement with a verified backup. |
| `bookexport.admin.history` | Operator | List and inspect retained content-free publication records. |
| `bookexport.admin.recovery` | Operator | List and inspect content-free crash-journal metadata and checksum reconciliation. It cannot mutate or recover files. |
| `bookexport.admin.reload` | Operator | Check a candidate configuration with `admin validate` and apply it with `reload`. |
| `bookexport.admin.debug` | Operator | View runtime, workflow, CMI, held-book, and no-write preview diagnostics. |
| `bookexport.export.cmi-markup` | False | Submit potential CMI directives, images or tags when markup restrictions are enabled. |
| `bookexport.export.placeholder-markup` | False | Submit potential placeholder syntax when markup restrictions are enabled. |
| `bookexport.admin.discard` | False | Preview and confirm retention of a single native draft. Filename suggestions require staged-list access too. |
| `bookexport.admin.prune` | False | Preview and confirm retention of an old finalized publication bundle. ID suggestions require history access too. |
| `bookexport.admin.refresh` | False | Request a full reload of CMI after a completed publication when enabled in configuration. |

Each diagnostic section checks its own effective permission. The parent
`bookexport.admin.debug` grants all five. Each child defaults to false when
not inherited.

| Child node | Scope |
| --- | --- |
| `bookexport.admin.debug.runtime` | Runtime, version, destination health and last failure |
| `bookexport.admin.debug.book` | Main-hand book statistics |
| `bookexport.admin.debug.cmi` | Detected plugins, output path, header and page marker |
| `bookexport.admin.debug.workflow` | Workflow paths, counts and integrity |
| `bookexport.admin.debug.preview` | Main-hand export diagnostics without saving. A supplied title still requires custom-title access. |

## Master Permission Boundaries

`bookexport.admin` includes these children:

- `bookexport.export`
- `bookexport.export.custom-title`
- `bookexport.info`
- `bookexport.help`
- `bookexport.admin.status`
- `bookexport.admin.list`
- `bookexport.admin.list.staged`
- `bookexport.admin.list.archive`
- `bookexport.admin.list.backups`
- `bookexport.admin.review`
- `bookexport.admin.approve`
- `bookexport.admin.publish`
- `bookexport.admin.history`
- `bookexport.admin.recovery`
- `bookexport.admin.reload`
- `bookexport.admin.debug`

The master omits `bookexport.stage` because `bookexport.export` already allows
the four author actions. Either grant works independently. Deny or remove both
to disable authoring. The master also omits both markup grants, discard, prune, refresh and `bookexport.admin.replace`. A sender
needs both publish and replace to stage a restore or replace a live file.
Granting replacement alone does not grant listing, review, approval or publication.

BookExport does not manually treat the master as an override. An explicit denial
of a child node remains authoritative when the permission provider supports normal
Bukkit child inheritance.

## Suggested Role Separation

Use these combinations when setting up local ranks.

| Role | Suggested permissions |
| --- | --- |
| Ordinary player | Defaults only: `bookexport.info` and `bookexport.help` |
| Signed-book author submitting drafts | `bookexport.stage` |
| Author submitting drafts with custom titles | `bookexport.stage` and `bookexport.export.custom-title` |
| Trusted author permitted to follow the server's normal workflow | `bookexport.export` and, if needed, `bookexport.export.custom-title` |
| Read-only draft reviewer | `bookexport.admin.list.staged` and `bookexport.admin.review` |
| Approval reviewer | Read-only reviewer nodes plus `bookexport.admin.approve` |
| Publisher | Staged-list/review nodes as required by policy, plus `bookexport.admin.publish` |
| Replacement publisher | Publisher permissions plus the separately reviewed `bookexport.admin.replace` |
| Recovery auditor | `bookexport.admin.status` for aggregate health and `bookexport.admin.recovery` for transaction IDs, actors, filenames, states, and checksums |
| Non-replacing administrator | `bookexport.admin` |

Use `strict-approval: true` to require an approval decision on staged content.
For two-person review, keep approval and publication grants on different staff
accounts. A single sender with both grants can perform both actions. Review the
text itself because CMI directives, actions and placeholders can become active.

## Filename Privacy and Tab Completion

The author's `mine` and `revise` commands check the actual staging player's
server UUID. The signed book's author, a matching username, or adopting a
legacy file does not establish ownership. These commands do not grant staff
list access or reveal another author's filenames.

Staged filenames may reveal draft titles. Tab completion therefore requires the
action permission **and** `bookexport.admin.list.staged` before exposing staged
filenames:

- Review and revision history completion need `bookexport.admin.review` plus staged-list access.
- Approve and Changes completion need `bookexport.admin.approve` plus staged-list
  access.
- Publication preview and publish completion need `bookexport.admin.publish` plus staged-list access.

The commands themselves still enforce their action permissions. List access is an
additional privacy boundary for discovery, not a substitute for an action node.

Recovery-journal metadata has its own privacy boundary. Status-only administrators
see clear/unresolved/unreadable counts, while `bookexport.admin.recovery` exposes
the complete transaction UUID, basename-only workflow filenames, publisher identity,
timestamps, byte counts, checksums, states, and read-only reconciliation result.

## Legacy Permission Aliases

Legacy `exportbook.*` nodes remain registered for existing permission data. They
default to false.

| Legacy permission | Grants |
| --- | --- |
| `exportbook.command` | `bookexport.admin`, with the same exclusions as the current master |
| `exportbook.export` | `bookexport.export` and `bookexport.export.custom-title` |
| `exportbook.list` | `bookexport.admin.list` for published listing only |
| `exportbook.help` | `bookexport.help` |
| `exportbook.reload` | `bookexport.admin.reload` |

New permission setups should use the `bookexport.*` namespace. The legacy nodes
exist for compatibility and do not add broader replacement access.
