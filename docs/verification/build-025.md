# BookExport 2.0.3 build 025 verification

Local release review on 2026-12-27, macOS 27.2.1 arm64. The maintained target is Paper 26.4.1 BETA build 91. The same main JAR runs on compatibility build 90. Both use protocol 779. The compile dependency is `io.papermc.paper:paper-api:26.4.1.build.91-beta`.

## Release bytes

| File under `build/libs/` | SHA-256 |
| --- | --- |
| `1MB-BookExport-v2.0.3-025-j25-26.4.1.jar` | `b3c8e94a3353ad032a85ed2d6ffc2c53df2caa34c461b6b5526e213a8784090e` |
| `1MB-BookExport-v2.0.3-025-j25-26.4.1-sources.jar` | `bbb56512ca63a56ac48e7b747eb83258b46a6c6cae191cb4d4fc91233c6877d0` |
| `1MB-BookExport-v2.0.3-025-j25-26.4.1-javadoc.jar` | `26d9c8b99390f2f8cba10aae9e759ad81a1c437d253e2b1ad198fab3eea6f836` |

The main JAR is 257,384 bytes. All three archives passed ZIP integrity checks. The expanded descriptor identifies `BookExport`, `com.mrfloris.exportbook.ExportBookPlugin`, version `2.0.3` and API `26.4.1`. The manifest and `build-info.properties` agree on the build, main filename, Java target, server filename, server digest and API. The packaged configuration and permission declarations match the previous source byte for byte. Command registration moved from the descriptor to Paper BasicCommand.

All 60 files in the main source and resource directories matched the sources archive. Every packaged class and processed resource matched the output used by the tests. The main JAR contains only BookExport classes, the manifest, plugin descriptor, generated build information and default configuration.

The owning source started at `b5931de`. The Library provided test runtimes, dependency evidence and compatibility records. The review found no later BookExport source or binary to merge. Recovery copies of the previous release, earlier attempts, logs and synthetic fixture data remain private outside the clean directory.

| Attempt | Outcome |
| --- | --- |
| 022 | First compile. The new history assertion incorrectly treated a staged draft as published. After correcting that expectation, all 276 tests passed on the same bytes. Packet testing exposed empty first-space completion. |
| 023 | A settings check incorrectly treated managed project properties as overrides. Retired before compilation. No JAR exists for this attempt. |
| 024 | Corrected the property check and first-space suggestions. The clean build passed 276 tests. Gameplay exposed error stack traces on deliberate review refusals. |
| 025 | Classified review refusals separately from damaged metadata. The clean build passed 277 tests. Two test-only extensions passed 281 and then 282 tests without recompiling or repackaging the plugin. |

## Build and verification

| Role | Oracle Corporation runtime observed | Actual home observed |
| --- | --- | --- |
| Gradle, main and test compiler, Javadoc | `25.0.5.1+4-LTS-20` | `/Library/Java/JavaVirtualMachines/jdk-25.0.5.1.jdk/Contents/Home` |
| JUnit worker and local Paper | `27.0.1.1+4-22` | `/Library/Java/JavaVirtualMachines/jdk-27.0.1.1.jdk/Contents/Home` |

The wrapper discovers installed homes dynamically. The paths in this table are observations only. Gradle 9.9.4 ran `./gradlew clean build --warning-mode all --offline` with strict verification. All 158 artifact and metadata SHA-256 entries matched independently maintained local verification records. The build rejects weaker modes, dependency verification rewrites during builds, wrong Java majors and toolchain property overrides. The Gradle distribution and wrapper JAR match [Gradle release checksums](https://gradle.org/release-checksums/).

The first extended run used `test verifyCandidate`. The final run used the following command on the same retained classes, resources and JARs, with `BOOKEXPORT_TEST_TMPDIR` set to a private case-sensitive APFS directory. Both runs compiled only test sources.

```bash
./gradlew check verifyReleaseMetadata --offline --warning-mode all \
  -x compileJava -x jar -x processResources -x sourcesJar -x javadocJar
```

JUnit 6.1.3 ran **282 tests in 27 suites**, with no failures, errors or skips. Both case-variant manifest tests ran. All 84 main classes and 38 final test classes have class-file version 69.0. The suite includes 44 simulated interruptions at publication boundaries, repeated read-only transaction scans, checksum and lock contention, the 32-request queue limit, timeout and worker interruption during shutdown, configuration rollback, filename placeholders, companion byte limits, five output profiles, blank pages and 100 writable pages of 1,024 UTF-16 units each.

Use `./gradlew verifyReleaseMetadata --offline` to check current documentation and the retained release bytes without a new compile. A new compile consumes the next unused number. See the [permanent build rule](../../README.md#permanent-build-numbering).

### Negative checks

A disposable copy passed the offline dependency and release checks, then rejected each deliberate inconsistency below. The checks passed again after restoration. None of these tasks ran `compileJava`.

- A wrong Paper API checksum stopped strict dependency resolution on the compile classpath.
- Stale plugin, compile API, maintained Paper and compatibility build references failed the documentation check.
- An edited `SHA256SUMS` failed the release check. Changing the approved main digest and its documentation together also failed against the actual JAR bytes.
- Supplying the build 91 server file as the build 90 fixture failed before startup.

## Exact server fixtures

| Paper build | Commit | Paperclip SHA-256 | Paper API SHA-256 |
| --- | --- | --- | --- |
| 90 | `2f41c8a` | `4fe63c65668d856c61fb827bdeaaad4388b3ef42a5ee7be0b49bf7aebe0dc52d` | `1f24b580f227d4d8fd4c5c80534b497ae8c3a45f2c750a110d0850a796f0b2b3` |
| 91 | `3e9f980` | `c96f71504de828fc0faa5999668722d7b9c895959880eb29661a35916200ca8f` | `76b12a8552568d74d4f65457feca6f8fa7ab4018b9109878701b7ff8d22d3817` |

`verifyPaperFixtures` checked both Paperclip hashes and API entries. Each QA run checked the installed plugin and dependency hashes, actual Java process, Paper commit, patched runtime and extracted API against the expected values. The plugin resolved all 74 external non-JDK method and field references on each runtime. No referenced member or declaring class carried a deprecated, obsolete, experimental, internal or removal marker in the class-file scan. The prior JAR had three obsolete command references. The only supported held materials remain written and writable books. The material review found no additional book type.

Review sources include the [Paper documentation index](https://docs.papermc.io/llms.txt), [release notes](https://papermc.io/news/26-4/), [roadmap](https://docs.papermc.io/paper/dev/roadmap/), [basic commands](https://docs.papermc.io/paper/dev/command-api/misc/basic-command/), [scheduling](https://docs.papermc.io/paper/dev/scheduler/), [global configuration](https://docs.papermc.io/paper/reference/global-configuration/), [exact API](https://jd.papermc.io/paper/26.4.1/) and [deprecations](https://jd.papermc.io/paper/26.4.1/deprecated-list.html). The changing Javadoc site was cross-checked against the two pinned binaries.

## Private optional integration fixtures

| Plugin | Version | SHA-256 |
| --- | --- | --- |
| CMI | 9.8.12.3 | `03eba86dfd510a82623bc80185393ac267d59a87d6db387ae2f0ef1d66a207e0` |
| CMILib | 1.6.1.6 | `2d052a075d7d432cebcf80d9969a546f4418cf94d8b1a9e652cccebc0d84fefb` |
| PlaceholderAPI | 2.12.4-DEV-270 | `db2534028323ec07faf5b389c3642df06cef9d6bb8b9b73f3a753a4fedaaaaca` |
| LuckPerms Bukkit | 5.5.98 | `834460be9730b36647c5c5b27fdbd06c4f67499df476775059a2fc5c477689c7` |
| LuckPerms Bukkit | 5.5.103 | `57c1607207fce73c420e43d724606f4611369a409ac10430488ed93bffb08471` |
| Vault | 1.7.4 filename, 1.7.3-CMI embedded | `e31f192d330d86584afd53eedc99765d2232eab8c7a250ecace4cf7185bfc463` |

These plugins are private runtime fixtures. BookExport has no hard dependency on them and bundles none of them.

## Isolated macOS validation

The final evidence covers **12 scenarios and 20 clean process exits**. Nine runs used the compatibility server, ten used the maintained server and one created the previous-release migration fixture. The two exploratory runs that exposed timing and empty-completion assumptions in the test client are described below and excluded from these totals. Both stopped cleanly. The corrected checks ran in fresh directories against the unchanged plugin.

The QA runner created fresh worlds, storage, workflow directories and synthetic whitelisted accounts under private local roots. It blocked outbound networking and restricted each Java process to its own root for writes. Only one loopback TCP listener was permitted per server, confirmed by process inspection. The JVM used UTF-8, `-Xms512M -Xmx2G`, two active processors and tiered compilation limited to level 1. The fixtures retained the book page threshold of 2,500, total multiplier of 1.5, disabled selector resolution and safe duplication and end-portal settings.

### Gameplay and restart

| Runtime | Optional plugins | Result |
| --- | --- | --- |
| 90 | None | Passed gameplay and restart |
| 91 | None | Passed gameplay and restart |
| 90 | CMI stack with LuckPerms 5.5.98 | Passed gameplay, integration and restart |
| 91 | CMI stack with LuckPerms 5.5.98 | Passed gameplay, integration and restart |
| 91 | CMI stack with LuckPerms 5.5.103 | Passed gameplay, integration and restart |

The protocol client joined as a restricted player, checked both command names and first-space suggestions, and exercised actual main-hand written and writable stacks. Tests compared the complete selected item before and after each workflow, including custom data, namespaced PDC, lore, glint override and custom model data where present. Output checks covered Unicode, hex color, page order, CMI pagination, viewer tokens, title guidance, direct mode, forced staging and the legacy title route.

Reviewed publication rejected requested changes and edited bytes. A separate process held the cooperative lock during direct and reviewed writes. Neither wrote a file. The tests covered `fail` and `unique` collisions, legacy files with spaces, implicit approval, long multibyte names, sidecars and archive IDs. Rapid requests produced distinct drafts and only one publication of the same draft. No completed operation left a journal behind.

On integrated runs, LuckPerms grants and denials used the UUID reported by the isolated server. A separate replacement grant was necessary, and the replacement backup and recorded SHA-256 matched the exact prior text. CMI reloaded the new CustomText at the tester's request and displayed the second page with the viewer placeholder resolved. The original published bytes kept the token. Standalone runs omitted the CMI reload hint.

An additional build 91 run checked both version commands and rejected an empty hand, ordinary book, enchanted book and writable book with no pages. A 100-page writable book included a 1,024-unit page and two blank pages, one at the end. The output matched exactly, with 99 page separators and no item changes.

### Permissions and backpressure

A separate integrated build 90 fixture used LuckPerms 5.5.103. It exercised an inherited group permission, restricted author, publisher, reviewer, approver, list and history access, explicit denials and the legacy `exportbook.command` node. Both root commands completed for privileged and restricted users. An action grant alone did not expose the staged filenames, and the legacy grant did not authorize replacement.

The initial negative completion probe waited for an empty packet. Inspection of the exact Paper implementation showed that it suppresses empty results. A fresh run bracketed each negative probe with successful requests and checked for delayed responses. All 11 negative probes kept the restricted data private. The client received 36 positive responses, including the permitted history ID before revocation.

Revoking custom-title access while 24 status responses remained outstanding prevented a queued export from running. Submitting 45 status requests at once returned 13 busy responses. The queue drained and the recovery report remained available. The held item and workflow files were unchanged.

After a clean restart, the legacy grant and explicit child denials remained effective. Both root commands still completed correctly. The help shortcut, `/bookexport:bookexport info` and `/bookexport:bexport status` worked. All six workflow files matched the pre-restart snapshot.

Each restart used the same private world as its first boot. The client rejoined with the original selected item, and history, approvals, configuration, file contents and modification times matched. Each standalone run compared 26 workflow files and each integrated run compared 30. Snapshots used SHA-256 and nanosecond timestamps, with size and timestamp for the lock sentinel. Clean exits recorded BookExport disable, player saves, all three world saves and region I/O completion.

### Failure and recovery

- On Paper build 90, a version 2 configuration stayed byte-identical in direct mode even with a staged setting. A pre-existing CustomText file survived. A future schema and overlapping directories both failed reload and preserved the active settings. A subsequent valid reload cancelled a waiting publish request under the old settings.
- A deliberately unreadable journal blocked reviewed publication. Read-only recovery list and detail commands did not mutate the fixture. The restart reported one critical entry and again refused publication. All seven files matched, including the approved draft, configuration and journal.
- On Paper build 91, deliberately malformed YAML disabled BookExport without altering the input or creating the publication destination. The next boot loaded a valid, unversioned configuration in version 1 direct mode, retained the custom destination and left the file unchanged.
- In the first disconnect trial, the client request reached Paper before the console backlog. A completed draft was already visible before the kick. Its manifest matched, with no pending transaction or publication. A fresh run waited for the first queued list response before submitting the player command. With 22 list responses still outstanding after disconnect, the waiting command produced no file or marker. The distinction matters for retries. An operation that already started can finish even if the player leaves.

### Upgrade from the previous release

The [previous release](build-021.md) ran in a separate private fixture on its original pinned Paper server with Oracle JDK 27. The archived server and plugin SHA-256 values matched that record. Its commands created four real sidecars from synthetic text, covering publication history, an explicit approval, a changes request and an edit after approval. The fixture also contained unrelated pre-existing text.

The previous server stopped cleanly. Separate fresh copies of the 12 files went to the two target servers. Each loaded the prior history without changing any workflow file or timestamp and rejected both the edited and changes-requested drafts. Each then published the approved content once under its original draft ID, retained the explicit approval and checksum, and rejected the repeat. All unrelated files remained unchanged and the transaction directory was clear. The original fixture was rechecked after each run.

### Log review and limitations

The normal gameplay, restart, permission, page-limit and upgrade scenarios produced no BookExport warnings or errors. The failure fixtures produced the expected two legacy-mode warnings, two reload refusals, one critical recovery summary and one invalid-configuration error. The latter two were deliberate failure tests.

The isolated environment generated offline authentication, service discovery and version-check noise. PlaceholderAPI could not reach its external hash list or eCloud. Java 27 reported reflective final-field mutation in LuckPerms' bundled Commodore library. Paper reported login listeners in LuckPerms and CMI that prevent use of its reconfiguration APIs. No checks, module restrictions or exploit settings were relaxed to suppress those messages.

The tests used synthetic Java clients and private local copies on macOS. Graphical rendering and mouse interactions, Bedrock clients, Windows launchers, other Oracle updates, external services and the entire production plugin set remain unverified. Fault injection models interrupted writes. It does not reproduce physical storage failure.

## Scope and rollback

This is a local release. No deployment, live mutation, publishing or push was performed. See [installation and rollback](../installation.md#rollback). Keep the previous runtime with its matching JAR and preserve all text, metadata and recovery evidence before any authorized change.
