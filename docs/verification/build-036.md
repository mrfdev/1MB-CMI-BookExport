# BookExport 2.3.0 build 036

Verified locally on 29 December 2026. All books, workflows and identities used for acceptance were synthetic. No production files or servers were accessed.

## Artifacts

| File in `build/libs/` | SHA-256 |
| --- | --- |
| `1MB-BookExport-v2.3.0-036-j25-26.4.1.jar` | `8eba1157b0dc8693c23c8dfca592ca1890031e92a075def05ef3732ef4ed76d5` |
| `1MB-BookExport-v2.3.0-036-j25-26.4.1-sources.jar` | `30a9655b534ac7d8d03d728b0e4a311b3fe663f389a6c9f724346bb8748db2f1` |
| `1MB-BookExport-v2.3.0-036-j25-26.4.1-javadoc.jar` | `11c57924154f9260eba8ae7cfcc5b2d177e0396233c0ddd8c29908f5d2fee2d4` |

The plugin used 115 compiled and processed files. The sources JAR matched 77 project inputs. The comparison excluded local Finder metadata. All archives passed ZIP integrity and checksum verification. The descriptor and build metadata matched the version, number, API and target.

## Build and regression tests

The [previous local candidate](build-033.md) exposed whitespace inside Markdown emphasis and literal MiniMessage actions in writable books. New tests reproduced both issues before the fixes. Attempts 034 and 035 were focused compiles without a packaged release. After worktree and receipt checks, `python3 scripts/verify-local.py --number 036` ran `./gradlew clean build --warning-mode all --offline` with strict verification, a case-sensitive test volume and no JDK downloads. Gradle 9.9.4 used the following installed tools, discovered with `/usr/libexec/java_home -F -v` on each invocation.

| Role | Vendor | Runtime | Observed home |
| --- | --- | --- | --- |
| Gradle, main and test compilation | Oracle Corporation | `25.0.5.1+4-LTS-20` | `/Library/Java/JavaVirtualMachines/jdk-25.0.5.1.jdk/Contents/Home` |
| JUnit and local Paper | Oracle Corporation | `27.0.1.1+4-22` | `/Library/Java/JavaVirtualMachines/jdk-27.0.1.1.jdk/Contents/Home` |

All 112 main and 47 test class files had major version 69, minor 0 (Java 25). All 365 tests in 35 suites passed with zero skips, errors or failures. Coverage included both case-variant checks, metadata privacy, component rendering, quota admission, actor-bound confirmations, changed backups, linked revisions, approval races, history navigation, permissions and recovery blocks.

## Server matrix

The compile API was `26.4.1.build.91-beta`. The same main JAR ran on each verified fixture. Both Paperclip files and their embedded API pins passed `verifyPaperFixtures`. Comparing the compiled plugin with both versioned APIs resolved 113 references per build with no missing or flagged references.

| Paper 26.4.1 | Paperclip SHA-256 | API SHA-256 |
| --- | --- | --- |
| BETA build 91, `3e9f980` | `c96f71504de828fc0faa5999668722d7b9c895959880eb29661a35916200ca8f` | `76b12a8552568d74d4f65457feca6f8fa7ab4018b9109878701b7ff8d22d3817` |
| compatibility build 90, `2f41c8a` | `4fe63c65668d856c61fb827bdeaaad4388b3ef42a5ee7be0b49bf7aebe0dc52d` | `1f24b580f227d4d8fd4c5c80534b497ae8c3a45f2c750a110d0850a796f0b2b3` |

22 of 22 private scenarios passed across 30 starts including restarts. Each used a fresh isolated server root per scenario, a loopback listener and denied outbound networking. All exited with code 0 after saving and disabling BookExport. The log review covered 298 recorded events and 152 metadata files. All 16 BookExport warnings and errors were expected from the invalid configuration, compatibility and damaged journal cases. External services were deliberately unreachable.

- Standalone and integrated scenarios covered staging, review, exact approval, changes, collision modes, queue pressure, full inventory metadata, byte comparisons, revisions, restore and clean restart.
- Role tests used server-confirmed UUIDs, including explicit child denials, revoked access, staging without direct export, suggestions and filename privacy.
- Boundary cases covered maximum pages, Unicode names and length limits. Invalid startup, old configuration, interrupted workflow and an upgrade from the previous maintenance line were checked separately.
- The integration set included CMI 9.8.12.3, CMILib 1.6.1.6, PlaceholderAPI 2.12.4-DEV-270, Vault 1.7.4 and LuckPerms 5.5.98 or 5.5.103. A separately authorized full CMI reload was followed by an independent viewer check of the labelled second page and its expanded placeholder.
- Additional checks covered offhand selection, separate markup grants, literal tag escaping, copy retention, single-use discard, history filters, prune age checks, Dutch diagnostics and the sample configuration. All ten synthetic fixtures worked on both builds, including click and hover data confined to the private component copy.
- The shareable [offline runner](../../scripts/paper-smoke.py) independently passed four more starts, including one restart per build, using only the verified plugin and local server inputs. It used the same `--candidate` path as the manual workflow. Seven Python regressions passed for number reuse, early failure, stale artifacts, skipped tests, synthetic commands, documented settings and permissions, and local links. The GitHub workflow was parsed locally and its run block syntax checked. No remote job was dispatched.
- Both builds upgraded independently from the previous maintenance and mainline versions. In the mainline case, the older revision stayed blocked. Publishing the newer revision preserved its draft ID and the original chain across staging and archive.
- An additional integrated run on each build used a fresh copy of a synthetic replacement manifest with old fixture dates. A revoked permission and a stale confirmation each blocked pruning. The successful action retained the archived text, backup and manifest with matching SHA-256 values in the receipt. A newer published file stayed unchanged.

## Release documentation

The documentation guard originally treated both valid Paper filenames in the local setup guide as stale. It now accepts the two pinned build filenames case-insensitively. A negative fixture containing two other build numbers and one different Paper version was rejected as expected. The checks cover 34 declared permission nodes, 35 configuration keys and 105 local links. `./gradlew verifyReleaseMetadata --offline --warning-mode all` passed against the unchanged JARs.

## Coverage per Paper build

| Local scenario | Starts per fixture |
| --- | ---: |
| Standalone author and publication workflow, restart | 2 |
| Integrated workflow, CMI viewer and restart | 2 |
| Role boundaries, queued permissions and overload | 1 |
| Limits and edge cases | 1 |
| Legacy configuration and damaged journal restart | 2 |
| Invalid startup and repaired configuration | 2 |
| Maintenance upgrade | 1 |
| Mainline upgrade with linked revisions | 1 |
| Offhand, markup, refresh, history, discard and language | 1 |
| Synthetic book set and rendering checks | 1 |
| Aged replacement retention and confirmation safety | 1 |
| Separate shareable smoke runner, first start and restart | 2 |
| **Total per Paper build** | **17** |

Across both builds, all 34 server starts ended with clean shutdown. The final repeat of all 365 JUnit tests also passed without skips against the same plugin classes. The protocol checks cover command and component data. Visual layout, actual clipboard behavior, accessibility and Bedrock rendering require separate client evidence. The [manual checklist](../../checklist-bookexport.md) is a reusable test form.
