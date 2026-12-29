# Installing and Updating BookExport

BookExport 2.3.0 build 036 targets Paper 26.4.1 and Java 25 bytecode. Older Paper,
Minecraft, and Spigot releases, plus Java runtimes below 25, are intentionally
unsupported.

## Requirements

- A Paper 26.4.1 server on the beta channel. The plugin compiles against Paper API
  `26.4.1.build.91-beta` and declares `api-version: 26.4.1`.
- A Java 25 or newer runtime for Paper. Building from source requires installed
  Oracle JDK 25 and 27. This release uses JDK 25.0.5.1 for compilation and
  JDK 27.0.1.1 for JUnit and the isolated Paper smoke test.
- Filesystem write access for the BookExport data directory, its fixed transaction
  journal, and all four configured workflow directories.

Paper is the only required runtime plugin/API. CMI is optional to BookExport itself,
but it is needed when the published `.txt` files are intended to be displayed as
CMI CustomText entries. See [Integrations](integrations.md) for the exact
relationship.

## Verify the release or build a new candidate

The tested release is `build/libs/1MB-BookExport-v2.3.0-036-j25-26.4.1.jar`. Its SHA-256 is
`8eba1157b0dc8693c23c8dfca592ca1890031e92a075def05ef3732ef4ed76d5`.
With all three retained JARs and `SHA256SUMS` in `build/libs/`, run the following from the project root.

```bash
./gradlew verifyReleaseMetadata --offline
(cd build/libs && shasum -c SHA256SUMS)
```

Only the main JAR belongs in the server's `plugins/` folder. Keep source and Javadoc archives private and outside plugin discovery.

To compile a **new candidate**, follow the [permanent build numbering rule](../README.md#permanent-build-numbering). Preserve tested bytes outside `build/`, reconcile the counter with the highest attempt across all locations, then use the canonical command.

```bash
./gradlew clean build --warning-mode all
```

Gradle 9.9.4 reserves the next unused number in `gradle/build-number.txt` before every plugin compilation. This includes fixes, deliberate recompiles and failed attempts. Retire a failed attempt manually if it stops before the reservation hook. Never reuse numbers or rename a JAR to change its version. Testing an unchanged artifact consumes no number.

On macOS the wrapper resolves `/usr/libexec/java_home -F -v 25` and `/usr/libexec/java_home -F -v 27` each time. Use `BOOKEXPORT_BUILD_JAVA_HOME` and `BOOKEXPORT_TEST_JAVA_HOME` to select other installed Oracle patches or to build elsewhere. On Windows set both and use `gradlew.bat`. Gradle and the main and test compilers use Oracle JDK 25 with Java 25 bytecode. The JUnit worker and local Paper runs use Oracle JDK 27. JDK downloads are disabled. Keep dependency verification strict. Add `--offline` when the wrapper and all pinned dependencies are cached.

Before smoke tests, set `BOOKEXPORT_PAPER_90_JAR` and `BOOKEXPORT_PAPER_91_JAR` to the two local server files. Use `./gradlew verifyPaperFixtures --offline`. Exercise the same plugin SHA-256 on both, in separate loopback-only roots with fresh disposable data. See the [release record](verification/build-036.md).

On compatibility build 90, BookExport still reports build 91 as its compile target. Confirm the running Paper build from the startup log and the `Server` line in `/bookexport info`. Use the same main JAR on both servers.

Use the [local verification workflow](local-testing.md) to check a candidate without copying any private server state. Keep the staging JSON and retained directories in the recovery backup, including files whose names begin with a dot.

## Clean installation

1. After deployment authorization, stop Paper cleanly and suspend other writers. Back up the entire existing CMI CustomText directory and any configured publication path, even if BookExport has never been installed. Record which files and directories were absent.
2. Copy `1MB-BookExport-v2.3.0-036-j25-26.4.1.jar` into the server's `plugins/`
   directory.
3. Confirm there is no second or older BookExport JAR in `plugins/`. Paper must
   discover exactly one copy.
4. Start Paper with Java 25 or newer. Do not use Bukkit `/reload` or a hot-reload
   plugin.
5. Wait for BookExport's own enabled line after Paper startup. On first start, BookExport creates `plugins/BookExport/config.yml` and validates
   or creates its workflow directories. The packaged configuration uses staged
   review and publishes to `plugins/CMI/CustomText/`.
6. Review the readiness checks below before granting author or publisher access.

If BookExport cannot parse the configuration, create and validate a workflow
directory, or write its probe file, it logs the reason and disables itself rather
than running with partially validated storage.

## Updating an existing installation

1. Stop Paper and prevent external tools from writing to the BookExport workflow
   directories.
2. Back up the existing BookExport JAR, `plugins/BookExport/config.yml`, staging,
   archive, backup, transaction, and configured published directories as one
   recovery set.
3. Remove the old BookExport JAR from `plugins/` and install the build 036 main JAR.
   Do not install both versions together.
4. Keep the existing `config.yml`; do not overwrite it blindly with the packaged
   file. Compare settings and migrate deliberately when needed.
5. Start Paper cleanly and confirm the installed version and build.
6. Run the runtime and workflow readiness checks. Existing data is not moved or
   rewritten during startup.

An existing version 1 or 2 configuration remains in direct compatibility mode. It does
not become staged merely because the JAR was updated. Follow the
[version 2 migration procedure](configuration.md#migrating-a-version-2-configuration)
when the review-first workflow is ready to be adopted.

## Rollback

A rollback requires the previous plugin **and its matching workflow snapshot**. Earlier versions cannot enforce supersession links and may reject the new `restored` origin. Preserve hidden `.bookexport-revision-*.link` records, creation markers, transaction journals and all sibling files. Do not mix a newer staging tree with an older writer.

1. Stop publication and other writers. Preserve all post-change files, especially journals, paired sidecars, archives and replacement backups. Record checksums before any restore. Never replay a possibly committed operation.
2. With separate authorization, stop Paper and move the new plugin JAR outside discovery. For a first installation, leave BookExport absent. For an update, restore the previous JAR only with its compatible Paper runtime and matching configuration.
3. Reconcile newly written text with the pre-change backup. Treat the BookExport data folder, configured roots and CMI CustomText as one recovery set. Keep unrelated CMI files and later legitimate edits. If there are conflicting changes, stop and reconcile them before replacing anything.
4. Start cleanly, confirm expected versions or absence, compare restored checksums and verify CMI content. When BookExport is enabled, inspect the read-only recovery report before resuming publication. Never assume that the previous plugin is supported on the new server.

## Permissions before use

`/bookexport info` and permission-filtered help are available to everyone by
default. Export, review, publication, list, status, reload, and debug capabilities
default to operators. Grant those capabilities only to trusted authors or staff.

`bookexport.admin` grants the non-replacing administration workflow. It deliberately
does not grant `bookexport.admin.replace`; replacement must be granted separately
to the smallest appropriate group. Book content can contain CMI directives and
placeholder-looking tokens that become active after CMI loads the published text.

See [Permissions](permissions.md) for every node and default.

## Readiness checks

Run these after a clean install or update:

1. Confirm the startup log contains an enabled line for BookExport `2.3.0`, build
   `036`, artifact `1MB-BookExport-v2.3.0-036-j25-26.4.1.jar`, Java target `25`,
   Paper `26.4.1` beta build `91`, API `26.4.1.build.91-beta`, and the intended
   workflow and paths.
2. Confirm `/version BookExport` reports version `2.3.0`.
3. Run `/bookexport info` and `/bookexport version`; confirm both report build
   `036`, Paper `26.4.1` beta build `91`, exact compile API
   `26.4.1.build.91-beta`, Java target `25`, and the clickable canonical
   documentation URL:
   `https://docs.1moreblock.com/custom-server-plugins/bookexport/`.
4. Run `/bookexport status` and `/bookexport admin status`. Confirm both show the
   generated artifact, Java/Paper targets, exact API, configuration version `3` on a fresh
   installation, workflow `staged`, collision default `fail`, and writable,
   non-overlapping staging, published, archive, backup, and fixed transaction
   directories. `Recovery journal` must report `clear`; otherwise stop publication
   and inspect `/bookexport admin recovery list` before granting author or publisher
   access.
5. Run `/bookexport debug runtime`, `/bookexport debug workflow`, and
   `/bookexport debug cmi`. Confirm the expected live Java/Paper build, no recorded
   failure, expected integration presence, renderer profile, header, and page marker.
6. With a disposable written book or book and quill in the main hand, run
   `/bookexport debug preview <title>`. Confirm the destination, sanitized filename,
   page count, UTF-16 units, and UTF-8 bytes without writing a file.
7. When an in-game test is possible, complete one disposable staged workflow:
   stage, inspect the `.txt`, review the content-free manifest, approve its current
   checksum, publish with `fail`, inspect history, run `/cmi reload`, and open the
   resulting CustomText entry. Remove only that clearly identified fixture after
   testing.

The preview and held-book diagnostics require a player. Information, status, lists,
review, history, publication, reload, and non-book diagnostics can also be run from
the console when the sender has the required permission.

## After publication

The default [CMI refresh policy](integrations.md#cmi-refresh) is manual. For a
CMI-backed installation, review the published file and check it as a viewer.

```text
/cmi reload
/cmi ctext <name> <player>
```

If an archive, manifest, or journal warning appears, first reconcile the outcome with `/bookexport admin recovery list`. Do not repeat publication or reload CMI on the strength of the live filename alone.

Use the published filename without `.txt` as the CustomText name. Exact CMI command
availability is controlled by the installed CMI configuration and permissions.
