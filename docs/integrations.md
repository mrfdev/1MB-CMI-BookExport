# BookExport Integrations

BookExport has one required platform dependency: Paper. It deliberately avoids
linking against the APIs of CMI, CMILib, PlaceholderAPI, LuckPerms, and Vault.
`plugin.yml` declares no `depend` or `softdepend` entries, so those optional plugins
do not control whether BookExport loads.

## Compatibility and tested stack

| Component | Relationship | Verified target or tested version |
| --- | --- | --- |
| Paper | Required server and production API | Paper 26.4.1 `BETA` build 91; compile API `26.4.1.build.91-beta` |
| Java | Required runtime and bytecode target | Java 25 class files; Oracle Java 27.0.1.1 used for the local smoke test |
| CMI | Optional consumer of published CustomText files | CMI 9.8.12.3 tested |
| CMILib | CMI's dependency, not BookExport's dependency | CMILib 1.6.1.6 tested alongside CMI |
| PlaceholderAPI | Optional resolver used by CMI or other display plugins; no BookExport expansion | PlaceholderAPI 2.12.4-DEV-270 tested alongside CMI |
| LuckPerms | Optional Bukkit permission provider | LuckPerms 5.5.98 and 5.5.103 tested |
| Vault | No BookExport relationship | Vault 1.7.4 file, 1.7.3-CMI embedded, included for CMI |

The release matrix uses standalone servers and integrated servers. The recorded
stack uses LuckPerms 5.5.98 on both Paper builds. The maintained Library stack
uses LuckPerms 5.5.103 for the main gameplay run on build 91 and a separate
permission and queue test on compatibility build 90. All instances use synthetic
players, fresh workflow roots and the same BookExport artifact.

Zrips recommends pairing CMI 9.x with the current CMILib. The verified CMI JAR
declares CMILib as a required plugin. [Zrips pairing guidance](https://www.zrips.net/cmilib/faq/)

## Paper and Adventure text

Paper 26.4.1 beta build 91 supplies the server API and Adventure component types
used to read modern written-book pages and send chat components. BookExport targets
Java 25 class files, compiles against `26.4.1.build.91-beta`, and declares
`api-version: 26.4.1`; Spigot and earlier Paper/Minecraft versions are not supported.

The Paper-aligned Adventure API listed in the Gradle test configuration supports
unit tests. BookExport does not bundle a separate Adventure runtime JAR.

## CMI CustomText

CMI loads UTF-8 files from the configured destination. With packaged defaults
BookExport publishes into the following directory.

```text
plugins/CMI/CustomText/
```

The `cmi` renderer writes `<AutoPage>` as a controlled first line, converts colors
to CMI's `{#RRGGBB}` form, converts supported decorations and resets to ampersand
codes, and inserts `<NextPage>` between Minecraft pages. There is no CMI API
dependency. The optional [page settings](configuration.md#optional-cmi-and-page-settings)
can add a label immediately after each boundary. In the [CustomText grammar](https://www.zrips.net/cmi/custom-text/),
the first line holds directives. The following two-page fixture was tested with
a viewer placeholder.

```text
<AutoPage>
{#12ABEF}First 雪 ＜Hidden＞
<NextPage>
<pageLabel:Page 2 of 2>
PageTwo %cmi_user_display_name%
```

BookExport also retains a zero-content `.bookexport-publication.lock` sentinel in
this directory. It is not a `.txt` CustomText entry. BookExport takes a non-blocking
exclusive lock on that sentinel during direct and reviewed publication so cooperating
BookExport processes cannot write concurrently. Do not delete or replace it while a
server may publish. Other editors must deliberately honor the same sentinel because
operating-system file locks can be advisory. This defense-in-depth lock does not make
sharing workflow roots between Paper installations supported; their recovery journals
would remain separate.

### CMI refresh

By default, an administrator checks the successful publication or direct export
and runs the following commands. Verify the page and placeholders as the target viewer.

```text
/cmi reload
/cmi ctext <name> <player>
```

The optional `cmi-refresh: true` setting requires `bookexport.admin.refresh` in
addition to the publication grants. After a completed reviewed publication in
CMI mode with CMI enabled, BookExport requests the fixed console command
`cmi:cmi reload`. It never substitutes user-controlled values. This is a **full
CMI reload**. No CustomText-only reload target was identified in the tested CMI
9.8.12.3 dispatcher or documented workflow. Recheck that scope before enabling
the option with another CMI version.

A successful command dispatch only confirms the request. The local integration
test independently checked CMI's reload message, page two and the viewer's
resolved name on both Paper builds. If refresh fails, verify the existing file
and refresh CMI manually. Do not republish to trigger a reload. Leave this
setting off for a custom destination or for a busy server. Direct exports,
staging and incomplete publications never request a refresh.

Crash-journal scanning and `/bookexport admin recovery list|show` never invoke CMI,
run a command, or reload a plugin. If a transaction stopped after its live move,
CMI's in-memory view may therefore remain older than the file on disk. Preserve the
reported files, reconcile the checksums manually, and reload CMI only after an
administrator has deliberately resolved the publication state.

Without CMI, BookExport can still stage, review, archive, back up, and write text
files. The default published directory may be created even when CMI is absent, but
there is no CMI viewer for those files. Successful publication and direct export
show the `/cmi reload` hint only when CMI is enabled and the operation finished without pending archive, manifest or journal work. `/bookexport debug cmi` reports
the installed versions of CMI, CMILib, and PlaceholderAPI.

The default profile preserves CMI directives, action tags and placeholder-looking text. These can become active when CMI displays the file. Restrict markup submissions, enable angle-bracket escaping where appropriate and inspect the actual text before approval.
Grant export and publication permissions only to trusted users.

CMI format reference: [CMI CustomText](https://www.zrips.net/cmi/custom-text/).

## CMILib

BookExport does not compile against or call CMILib. CMILib is present only when the
installed CMI version requires it. `/bookexport debug cmi` shows its detected plugin
version to help diagnose the surrounding CMI stack; BookExport behavior does not
change based on that value.

## PlaceholderAPI

BookExport does not register a PlaceholderAPI expansion and does not resolve PAPI
or CMI placeholders. A token such as `%cmi_user_display_name%` is written unchanged.
CMI may resolve that token later for the player viewing the CustomText when the
server's CMI/PlaceholderAPI setup supports it.

This deferred behavior is useful for per-viewer text, but it is also a reason to
review authored content before publication. A token being preserved is not proof
that an installed expansion recognizes it. `/bookexport debug cmi` reports
PlaceholderAPI presence for diagnostics only.

## LuckPerms and Bukkit permissions

BookExport checks Bukkit permission nodes. LuckPerms is an optional way to manage
those nodes; BookExport does not call its API and does not require a particular
permission plugin. Bukkit operator/default behavior applies when no external
permission provider changes it.

Use the actual server UUID for LuckPerms user commands, including Bedrock identities.
Use a trusted local record when the player is offline. Reject ambiguous identities.
BookExport stores player UUIDs in workflow metadata and never resolves account names online.

Use [Permissions](permissions.md) as the authoritative node list. In particular,
`bookexport.admin` excludes `bookexport.admin.replace`, so permission inheritance
does not accidentally authorize replacement of a live file.

## Vault

BookExport has no economy, chat, or permissions integration through Vault. It does
not require Vault and does not use the Vault API. A server may install Vault for CMI
or other plugins, but that is unrelated to BookExport.

## Other renderers

`mini` uses Adventure to serialize signed visual styles. `plain` and `markdown`
are intended for document workflows. All profiles write UTF-8 text. The optional
private JSON captures component data, including interactions. See
[component storage](operations.md#private-components) for its lifecycle.
