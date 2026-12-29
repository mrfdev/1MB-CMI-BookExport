# Repeatable local checks

All server input paths must point to **local test fixtures**. The runner takes no host, server directory, login or RCON credentials. It copies pinned inputs into fresh, private folders. It never uses an existing world, permission database, player file, CustomText directory or licensed plugin.

## Prerequisites

Use macOS with `sandbox-exec`, Python 3.9 or later, Git, the installed Oracle JDKs, the verified Gradle wrapper distribution and the strict dependency cache. The normal wrapper resolves Oracle 25 for Gradle and both compilers, and Oracle 27 for JUnit and local Paper. It targets Java 25 bytecode. Set `BOOKEXPORT_BUILD_JAVA_HOME` or `BOOKEXPORT_TEST_JAVA_HOME` only to select another installed Oracle home of the required major version. Do not enable automatic downloads.

Supply local test paths. The Mojang server input must be the cached, unmodified 26.4.1 bundler. The runner checks its SHA-256 and the Paperclip hashes. The EULA file must already have been accepted by an authorized operator. The scripts do not accept it.

```sh
export BOOKEXPORT_PAPER_90_JAR="/path/to/test/Paper-26.4.1-90.jar"
export BOOKEXPORT_PAPER_91_JAR="/path/to/test/Paper-26.4.1-91.jar"
export BOOKEXPORT_MOJANG_JAR="/path/to/test/cache/mojang_26.4.1.jar"
export BOOKEXPORT_TEST_EULA="/path/to/test/eula.txt"
export BOOKEXPORT_TEST_TMPDIR="/path/to/private-case-sensitive/test-tmp"
```

Use a private, writable, case-sensitive filesystem for the test temporary directory. The candidate workflow rejects skipped tests, including the two case-sensitive checks.

## Recheck an unchanged release

Run these commands from the repository root with the three accepted JARs and `SHA256SUMS` still in `build/libs/`. They do not compile a plugin or consume a build number.

```sh
python3 -B scripts/test_local_tools.py
./gradlew verifyReleaseMetadata verifyPaperFixtures --offline --warning-mode all
python3 scripts/paper-smoke.py
```

Each fixture starts twice in its own sandbox on a free loopback port with outbound networking denied. A connection warning from external Minecraft services is expected. The runner checks the actual listener, runtime hash and enabled release. It seeds a two-page synthetic text draft, confirms strict refusal, approves and publishes it, then verifies exact bytes, explicit history, a clear journal and clean shutdown before and after restart. Only local logs remain under `.scratch/`. CMI display, player permissions and client interaction are separate tests.

## Build a new candidate

1. Run `git worktree list` and `python3 scripts/verify-local.py`. Without an argument the script only inspects the local sequence.
2. Check any external attempt, installation, delivery or archive evidence. If it is higher, first advance `gradle/build-number.txt` to that high-water mark. Run the preflight again. Stop other compiles in all checkouts.
3. Run `python3 scripts/verify-local.py --number NNN` with the next unused padded number shown. This runs the canonical `./gradlew clean build --warning-mode all` with `--offline`, checks JUnit results and fixtures, then executes `python3 scripts/paper-smoke.py --candidate`. The latter can be rerun independently on the same packaged candidate.
4. Save the new artifacts and logs privately, run the extended integration and manual checks and review the results. Only then change `gradle/release.properties` and release documentation. Recheck with `verifyReleaseMetadata`.

The script takes a cooperative lock in the primary worktree's `.gradle/bookexport/`, checks the counters, receipts, verification records and packaged names, mirrors attempt receipts and preserves previous artifacts and reports under `.scratch/` before cleaning. Gradle reserves the compiling checkout's number. The helper also retires a number if Gradle fails before reservation. After an interruption check every receipt and log, including those outside the checkout. Never reuse a number. Direct wrapper invocations, other clones and other machines require the same manual serialization and reconciliation.

### Manual CI entry point

[The workflow](../.github/workflows/bookexport.yml) accepts a manually supplied number on `master`. It has no push, pull request or schedule trigger. It requires a dedicated, trusted self-hosted macOS runner labelled `bookexport-isolated`. Pre-provision the inputs above and point `BOOKEXPORT_CI_CHECKOUT` to a clean, trusted worktree at the exact requested commit. The runner must share the reconciled build sequence. Use a disposable checkout with no production credentials. Review the selected revision before dispatch.

The job checks the commit and working tree, invokes the same local script and leaves evidence and the consumed number in the checkout. It has no token permissions and performs no checkout, artifact upload, release, commit, push or deployment. Reconcile the updated counter with the source branch before the next build. If the private inputs, dedicated runner or shared sequence are unavailable, leave the job unconfigured.

## Synthetic books

```sh
python3 scripts/book-fixtures.py BookQa
python3 scripts/book-fixtures.py BookQa formatted
```

The generator prints console commands. It never connects to a server. Use them only on a disposable, isolated test server with the named tester connected. The long fixture needs console input. Hold the resulting item and use `/bexport preview` followed by `/bexport stage`. Supply a title for a book and quill. Check both hands with distinct books and repeat using `--offhand`.

| Fixture | What to check |
| --- | --- |
| `one` and `three` | No initial separator, then one marker between source pages |
| `unicode` | Accents, a combining mark, CJK, emoji and right-to-left text |
| `formatted` | Styled signed components, inherited style changes and Markdown emphasis |
| `placeholder` | Literal token at export and viewer-specific resolution in a separate CMI test |
| `malformed` | Incomplete color sequences remain readable |
| `empty` | Trailing lines, an empty middle page and opt-in empty-page text |
| `near-limit` | 100 writable pages, 1,024 UTF-16 units on the first page and 99 boundaries |
| `literal` | Literal page controls, authorization and escaped angle brackets |
| `actions` | Interactive data stays out of rendered text. Check the optional private JSON separately. |

Keep the [manual checklist](../checklist-bookexport.md) separate for operator and restricted-user runs. Inspect clipboard, hover and accessibility with actual graphical clients. Keep any screenshots or server logs private until reviewed for sensitive content.
