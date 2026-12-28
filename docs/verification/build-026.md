# BookExport 2.2.0 build 026 verification

Local release verification on macOS, 2026-12-28. Compile target Paper 26.4.1 BETA build 91 with API `26.4.1.build.91-beta`. The same plugin bytes ran on compatibility build 90. No live server access or production data was needed.

## Release bytes

| File in `build/libs/` | SHA-256 |
| --- | --- |
| `1MB-BookExport-v2.2.0-026-j25-26.4.1.jar` | `342bc5075ff65224d0f7a584dd6adb9f168e7a227a38c81fc96747a847238831` |
| `1MB-BookExport-v2.2.0-026-j25-26.4.1-sources.jar` | `7429c3606a3d0aa6cbf6b6b2ea646ec1108656e17c4e2342b0ca94af59e24633` |
| `1MB-BookExport-v2.2.0-026-j25-26.4.1-javadoc.jar` | `0d1c54587b2afb154278a840ce8474e3ae1493564430d6a5c1a05419c9d92e9c` |

The plugin is 317,864 bytes. All three archives passed ZIP integrity checks. The main JAR matched all 104 compiled classes and processed resources, including the expanded descriptor and build properties. The sources JAR matched all 72 source and resource inputs. Only the main JAR belongs in plugin discovery.

The [previous verification](build-025.md) and its original files remain available. The next-version worktree started with a separate source snapshot in `a028ae8`. The high-water mark was checked against retained artifacts and attempts before Gradle reserved 026. An ignored attempt receipt also prevents the existing checkout from reusing this number.

## Build and tests

| Role | Oracle Corporation runtime observed | Actual home observed |
| --- | --- | --- |
| Gradle, javac and Javadoc | `25.0.5.1+4-LTS-20` | `/Library/Java/JavaVirtualMachines/jdk-25.0.5.1.jdk/Contents/Home` |
| JUnit worker and local Paper | `27.0.1.1+4-22` | `/Library/Java/JavaVirtualMachines/jdk-27.0.1.1.jdk/Contents/Home` |

These paths record observations. Use dynamic discovery through the wrapper for each run. Dependency verification was strict and all dependencies were available offline. The wrapper used Gradle 9.9.4. All 101 plugin classes and 43 test classes were non-preview Java 25 bytecode, class version 69.0.

The clean build passed 334 tests. A test-only extension added command routing, packaged permission defaults and all eight combinations of the review, approval and publish controls. The final **344 tests in 32 suites** passed with zero failures, errors or skips. JUnit ran with `BOOKEXPORT_TEST_TMPDIR` on an isolated case-sensitive APFS volume. Both case-variant manifest tests ran. The second invocation reused the original main classes, resources and JARs.

```sh
./gradlew verifyPaperFixtures resolveVerifiedDependencies --offline --warning-mode all
./gradlew clean build --warning-mode all --offline --continue
./gradlew check --offline --warning-mode all -x compileJava -x jar -x processResources -x sourcesJar -x javadocJar
```

Coverage includes the earlier publication fault injections, ownership ambiguity, legacy permissions, stale versions, reused filenames, decision changes, invalid settings, collision refusal without implicit adoption, quota refusal, corrupted restore inputs, revision endpoints and interrupted links. The tests compare exact bytes and review metadata before and after refused operations.

## Paper checks

| Runtime | Paperclip SHA-256 | API SHA-256 |
| --- | --- | --- |
| 91 | `c96f71504de828fc0faa5999668722d7b9c895959880eb29661a35916200ca8f` | `76b12a8552568d74d4f65457feca6f8fa7ab4018b9109878701b7ff8d22d3817` |
| 90 | `4fe63c65668d856c61fb827bdeaaad4388b3ef42a5ee7be0b49bf7aebe0dc52d` | `1f24b580f227d4d8fd4c5c80534b497ae8c3a45f2c750a110d0850a796f0b2b3` |

The [Paper documentation index](https://docs.papermc.io/llms.txt), [basic command guide](https://docs.papermc.io/paper/dev/command-api/misc/basic-command/), [26.4.1 BasicCommand contract](https://jd.papermc.io/paper/26.4.1/io/papermc/paper/command/brigadier/BasicCommand.html), [configuration guide](https://docs.papermc.io/paper/dev/plugin-configurations/) and [permission API](https://jd.papermc.io/paper/26.4.1/org/bukkit/permissions/Permissible.html) guided verification. The local class-file check resolved the same 87 external API members on each runtime. None were missing or marked deprecated, obsolete, experimental, internal or scheduled for removal. No direct server internals were referenced.

The final matrix used 14 isolated scenarios and 22 clean server starts including restarts. Every accepted run verified the installed plugin digest, Oracle JVM, local server and API pins, loopback-only sockets and clean shutdown. Each scenario below passed on both builds with separate disposable workflow roots.

| Scenario | What the run established |
| --- | --- |
| Standalone gameplay | Protocol clients exercised help, staging receipt, preview, item preservation, stale decisions, implicit approval, collisions, revisions, limits, strict options and localized labels. File contents and times survived restart. |
| Integrated gameplay | CMI, CMILib, PlaceholderAPI, LuckPerms and Vault loaded. CMI displayed page two and resolved a viewer placeholder. Independently authorized staff staged both archive and backup restores, then approved and replaced with a fresh verified backup. |
| Access control | Staging-only access on a direct server, restricted completion, UUID-based permissions, explicit child denial, queued revocation and queue saturation behaved as expected. |
| Limits and disconnect | Unsupported and empty items were rejected. A 100-page writable book produced 99 boundaries. The held item stayed intact. Queued work was dropped on disconnect. |
| Compatibility and recovery | An older direct configuration, forced staging, rejected reload, stale queue and unreadable recovery record were exercised. Restart preserved recovery evidence. |
| Invalid configuration | Startup failed closed. A corrected configuration allowed clean startup and shutdown. |
| Prior-version upgrade | Synthetic prior-release configuration, history, staged bytes and manifest identity survived the upgrade. Publication succeeded exactly once. |

## Audit and reproduction

The accepted runs logged 208 checkpoints and checked 86 metadata files for fixture content. The four gameplay restarts preserved every tracked workflow file and modification time, 39 per standalone run and 48 per integrated run. The integrated gameplay stack used CMI 9.8.12.3, CMILib 1.6.1.6, PlaceholderAPI 2.12.4-DEV-270, Vault and LuckPerms 5.5.98 on 90 or 5.5.103 on 91. Role checks also used the alternate LuckPerms versions. All grants to individual players used verified server UUIDs.

Twelve BookExport warnings were expected from the overlapping path, rejected reload and direct compatibility scenarios. Four expected errors reported deliberately unreadable recovery journals and invalid YAML. No unexpected BookExport log findings remained. External service discovery and version checks were unavailable in the isolated environment. All 23 sessions including the incomplete first client run stopped cleanly.

The retained release check is `./gradlew verifyReleaseMetadata --offline --warning-mode all`. It validates the version, hashes, descriptor, manifest, bytecode, generated build properties and documentation without compiling. The original source, protocol harness, private fixtures, logs and retained release copies were kept separate from the public-facing documentation.

## Limitations

The initial standalone 91 harness stopped reading a multi-line response after its header. The corrected harness waited for the trailing action control and repeated the run in a fresh instance with the same plugin SHA-256. The tests used synthetic Java protocol clients and private local integration fixtures. They do not verify graphical rendering, OS clipboard delivery, Bedrock clients, Windows launchers, external services or physical storage failure. Markup counts are advisory. Review the actual text before publishing. See [installation and rollback](../installation.md#rollback) before any deployment.
