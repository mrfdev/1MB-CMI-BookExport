# Build 021 verification

Verified on 2026-11-26 on macOS 27.2.1 arm64. BookExport 2.0.2 build 021 targets
Paper 26.3 STABLE build 263 (`26.3-263-main@894b2e1`) and compiles against
`26.3.build.263-stable`. The official `paper-26.3-263.jar` SHA-256 is
`949a1b05063d5bfd9ca324509d1d4726f2051e5bc81bc5f6f5d96f56f3a6e392`.
[Paper downloads service](https://fill.papermc.io/v3/projects/paper/versions/26.3/builds)

## Toolchains and build

| Role | Oracle Corporation runtime | JDK home |
| --- | --- | --- |
| Gradle, main and test compiler, Javadocs | `25.0.5.1+4-LTS-20` | `/Library/Java/JavaVirtualMachines/jdk-25.0.5.1.jdk/Contents/Home` |
| JUnit worker and Paper smoke servers | `27.0.1.1+4-22` | `/Library/Java/JavaVirtualMachines/jdk-27.0.1.1.jdk/Contents/Home` |

`./gradlew clean build --warning-mode all` uses Gradle 9.8.2. The JUnit worker
ran 253 tests, with 251 passes and two skips on case-insensitive APFS. The skipped
tests in `DraftManifestStoreTest` require distinct case-variant sidecar files.
All 76 packaged classes and 34 test classes have class-file major version 69 and
minor version 0, confirming Java 25 bytecode without preview features. The release
gate verifies the expanded descriptor, pinned build metadata, artifact names,
and current documentation. It compares the artifact digest to this record when
the compiler patch matches the release compiler. Native Windows wrapper execution
and rebuilding with a second Oracle JDK 25 patch remain unverified.

Toolchain checks confirmed dynamic discovery, explicit installed-home overrides,
wrong-major rejection, and disabled automatic detection and downloads in Gradle.
[Gradle 9.8.2 compatibility](https://docs.gradle.org/9.8.2/userguide/compatibility.html)

All three JARs passed ZIP integrity checks.

| Artifact under `build/libs/` | SHA-256 |
| --- | --- |
| `1MB-BookExport-v2.0.2-021-j25-26.3.jar` | `a4c2b9300e865b3777030e8c1a8c4a16c5fc0fdada93b3b1dad6fb3c0dd4145e` |
| `1MB-BookExport-v2.0.2-021-j25-26.3-sources.jar` | `8a0cac93c226aa69fb3b55f679478abfc50f2ebb838fce276f52b04eea68bf3b` |
| `1MB-BookExport-v2.0.2-021-j25-26.3-javadoc.jar` | `aedbf9838bfc9ed47a5f2ff4c516d313c64f2d3688edacc19c59d89c736929d1` |

## Platform and integrations

The review used Paper’s documentation index, 26.3 release notes, project setup,
and the published build’s Javadocs for signed and writable book metadata.
[Documentation index](https://docs.papermc.io/llms.txt) ·
[Release notes](https://papermc.io/news/26-3/) ·
[Exact API Javadoc archive](https://artifactory.papermc.io/ui/api/v1/download/universe/io/papermc/paper/paper-api/26.3.build.263-stable/paper-api-26.3.build.263-stable-javadoc.jar)

| Optional plugin | Version | SHA-256 |
| --- | --- | --- |
| CMI | [9.8.12.0](https://voxel.shop/product/228/cmi/updates) | `c8cc11ff6be1fda26c77e8454fc3b1a251583ec063621d6f95ac00f48c700bbf` |
| CMILib | [1.6.1.4](https://www.zrips.net/cmilib/) | `70dd77411430e3e62b84ea5bff715127d5c4343f35ec7d68c04d2f305a74de8c` |
| LuckPerms Bukkit | [5.5.92](https://metadata.luckperms.net/data/downloads) | `9a8dbe05ee18030a76c65900ab54c405e51c5b92373f6a4722db52ace9d7add0` |
| PlaceholderAPI | [2.12.3](https://github.com/PlaceholderAPI/PlaceholderAPI/releases/tag/2.12.3) | `fde03259f5af6938f3c33eeb4d814000a1adabf1d2304ce14970be81f609a437` |

The CMI descriptor requires CMILib. Zrips recommends the current CMILib for CMI
9.x. Vault was omitted because BookExport has no Vault integration. CMI reported
that its economy features would be limited. [Zrips pairing guidance](https://www.zrips.net/cmilib/faq/)

## Isolated Paper smoke tests

Both server instances used fresh loopback-only worlds and the exact JARs listed
above. One loaded the four optional plugins. The other loaded BookExport alone.
Oracle JDK 27 ran each server with `-Xms512M -Xmx2G -Dfile.encoding=UTF-8`.
The servers reached readiness, enabled BookExport, saved on `stop`, and exited
with code 0. A second startup and inspection left workflow file bytes and
modification times unchanged.

- Both stacks passed build metadata, status, help, configuration reload, history,
  and recovery inspection. Console fixtures covered legacy review and approval,
  collision refusal, unique publication, and replacement with exact-byte backup
  and archive checks. Holding the publication sentinel lock in another process
  blocked publication without writing a journal or changing the draft or live file.
- Headless protocol 777 clients staged a two-page signed book and a writable book.
  The signed draft retained its Unicode, hex color, page markers, and unresolved
  placeholder. The titled writable book exported in direct mode, and the no-title
  message directed the player to supply a title on the command they were using.
- LuckPerms denied export before the grant, allowed it afterward, inherited the
  staged-list permission through the admin node, and honored an explicit child
  denial. The permitted staged list contained the suggested publication action.
- CMI reloaded the published file and delivered page 2 to the viewing player.
  PlaceholderAPI resolved the preserved display-name token for that viewer.
  Standalone reviewed publication and direct export wrote their files without
  displaying a CMI reload hint. With CMI enabled both routes displayed the hint.

The loopback servers used offline fixture users. This covered live server packet
and permission behavior. The full graphical and multi-role matrix remains in the
[in-game beta checklist](../../checklist-bookexport.md). Paper logged its offline
mode warning and OSHI logged a macOS codename warning. LuckPerms' bundled
Commodore emitted a Java final-field mutation warning. No BookExport warning or
error occurred.
