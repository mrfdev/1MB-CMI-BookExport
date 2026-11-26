## Agent skills

### Issue tracker

Issues and specs are tracked in this repository’s GitHub Issues. See `docs/agents/issue-tracker.md`.

### Domain docs

This repository uses a single-context domain-doc layout. See `docs/agents/domain.md`.

## Local build and verification

- Run `./gradlew clean build --warning-mode all` from the repository root. The wrapper resolves installed Oracle JDK 25 and 27 homes with `/usr/libexec/java_home -F -v 25` and `/usr/libexec/java_home -F -v 27` on macOS. Set `BOOKEXPORT_BUILD_JAVA_HOME` and `BOOKEXPORT_TEST_JAVA_HOME` to use other installed Oracle JDK homes or to build on another platform.
- Oracle JDK 25 runs Gradle and compiles main and test sources with `--release 25`. `./gradlew test` forks JUnit on Oracle JDK 27. Gradle uses the validated local homes and keeps toolchain downloads disabled.
- Run local Paper smoke tests on the selected Oracle JDK 27, against the exact server build and SHA-256 pinned in `build.gradle`, with isolated workflow roots. The release number is monotonic and independent of Git commit counts. Update the current verification record in `docs/verification/` for a new release.
