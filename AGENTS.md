## Agent skills

### Issue tracker

Issues and specs are tracked in this repository’s GitHub Issues. See `docs/agents/issue-tracker.md`.

### Domain docs

This repository uses a single-context domain-doc layout. See `docs/agents/domain.md`.

## Local build and verification

- Run `./gradlew clean build --warning-mode all` from the repository root. The wrapper resolves installed Oracle JDK 25 and 27 homes with `/usr/libexec/java_home -F -v 25` and `/usr/libexec/java_home -F -v 27` on macOS. Set `BOOKEXPORT_BUILD_JAVA_HOME` and `BOOKEXPORT_TEST_JAVA_HOME` to use other installed Oracle JDK homes or to build on another platform.
- Oracle JDK 25 runs Gradle and compiles main and test sources with `--release 25`. `./gradlew test` forks JUnit on Oracle JDK 27. Gradle uses the validated local homes and keeps toolchain downloads disabled.
- Compile against Paper 26.4.1 beta 91. Run isolated macOS smoke tests on Oracle JDK 27 against the pinned beta 91 and compatibility build 90. Use fresh local copies, loopback only, with separate workflow roots. Never use live as a test environment.
- Before **every** plugin compilation, including a fix, failed attempt, or deliberate recompile, reserve the next unused BookExport number above every known source, attempted, packaged, delivered, or installed build. Gradle advances `gradle/build-number.txt` before `compileJava` runs. Keep its high-water mark with the source, reconcile any higher external evidence first and serialize builds across checkouts. Never roll it back, reuse a number, relabel an old JAR, or derive numbers from commit counts. Testing or verifying unchanged artifacts uses no number.
- If an intended build fails before Gradle can reserve the number, retire that number in `gradle/build-number.txt` before retrying. Record the failure without inventing a JAR. Keep the three-digit minimum padding. Preserve existing artifacts and evidence outside `build/` before a clean build.
- Keep strict dependency verification enabled. Check the actual JARs, class versions, descriptor, build metadata, SHA-256 and documentation. Record each accepted release in `docs/verification/` and verify the same bytes with `./gradlew verifyReleaseMetadata` without compiling. Preserve earlier evidence and private recovery copies.
- Use `BOOKEXPORT_PAPER_90_JAR` and `BOOKEXPORT_PAPER_91_JAR` with `./gradlew verifyPaperFixtures` to validate local Paperclip files before testing. Set `BOOKEXPORT_TEST_TMPDIR` to a private, writable case-sensitive directory to exercise both case-variant manifest tests on macOS.
- Run `git worktree list` before builds. Keep the compatibility line and next-version worktree on one sequence of attempted numbers. Reconcile all worktrees’ counters and ignored attempt receipts before compiling. A switch to a maintenance checkout must never reuse a number consumed on another line.
- For a local candidate, `python3 scripts/verify-local.py` reports the next number without writing. After reconciling external attempts, `--number NNN` serializes the canonical offline clean build across the registered worktrees. It preserves prior evidence, mirrors attempt receipts, checks zero skips, verifies both fixtures and runs the isolated smoke script. See [local verification](docs/local-testing.md). Never start a second build alongside it.
- Treat JSON source snapshots and retained directories as private workflow data. Preserve hidden files, receipts and both endpoints of revision chains. Discard and prune require separate grants and current, single-use confirmation. Never automatically delete recovery evidence or trigger a CMI refresh during recovery.
- Keep revision links with the staged and archived manifests during backup or migration. Verify both endpoints and the replacement backup before accepting restore changes. Never run an older writer against a workflow containing newer revision or restore metadata.
- Keep Bukkit inventory snapshots, sender checks, command registration and replies on the server thread. Perform workflow I/O on the bounded worker. Grant LuckPerms user nodes only to a verified server UUID. Never expose private fixtures, server data or licensed dependencies in version control.
