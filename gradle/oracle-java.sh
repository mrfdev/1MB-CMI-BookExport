# Sourced by gradlew. Keep this compatible with POSIX sh.
bookexport_java_error() {
    printf 'BookExport Java setup: %s\n' "$*" >&2
    exit 1
}

for bookexport_option in "$@" "${JAVA_OPTS:-}" "${GRADLE_OPTS:-}" \
    "${JAVA_TOOL_OPTIONS:-}" "${JDK_JAVA_OPTIONS:-}" "${_JAVA_OPTIONS:-}"; do
    case "$bookexport_option" in
        *org.gradle.java.*|*java.home=*|*java.vendor=*|*java.specification.version=*)
            bookexport_java_error 'Use BOOKEXPORT_BUILD_JAVA_HOME and BOOKEXPORT_TEST_JAVA_HOME for installed Oracle JDK overrides.' ;;
    esac
done

# Daemon criteria take precedence over org.gradle.java.home.
[ ! -f "$APP_HOME/gradle/gradle-daemon-jvm.properties" ] ||
    bookexport_java_error 'Remove the local Gradle daemon JVM criteria file so the validated Oracle JDK 25 can be selected.'

bookexport_jdk_home() {
    bookexport_major=$1
    bookexport_candidate=$2
    bookexport_override=$3
    if [ -z "$bookexport_candidate" ]; then
        [ -x /usr/libexec/java_home ] ||
            bookexport_java_error "Set $bookexport_override to an installed Oracle JDK $bookexport_major."
        bookexport_candidate=$(/usr/libexec/java_home -F -v "$bookexport_major" 2>/dev/null) ||
            bookexport_java_error "Oracle JDK $bookexport_major is unavailable. Set $bookexport_override to an installed Oracle JDK $bookexport_major."
    fi
    [ -x "$bookexport_candidate/bin/java" ] && [ -x "$bookexport_candidate/bin/javac" ] ||
        bookexport_java_error "$bookexport_override must point to a complete installed JDK: $bookexport_candidate"
    cd -P "$bookexport_candidate" && pwd
}

BOOKEXPORT_BUILD_JAVA_HOME=$(bookexport_jdk_home 25 "${BOOKEXPORT_BUILD_JAVA_HOME:-}" BOOKEXPORT_BUILD_JAVA_HOME) || exit 1
BOOKEXPORT_TEST_JAVA_HOME=$(bookexport_jdk_home 27 "${BOOKEXPORT_TEST_JAVA_HOME:-}" BOOKEXPORT_TEST_JAVA_HOME) || exit 1

bookexport_validate_jdk() {
    bookexport_settings=$("$1/bin/java" -XshowSettings:properties -version 2>&1) ||
        bookexport_java_error "Cannot run $1/bin/java"
    bookexport_actual=$(printf '%s\n' "$bookexport_settings" | sed -n 's/^[[:space:]]*java.specification.version = //p')
    bookexport_vendor=$(printf '%s\n' "$bookexport_settings" | sed -n 's/^[[:space:]]*java.vendor = //p')
    [ "$bookexport_actual" = "$2" ] && [ "$bookexport_vendor" = 'Oracle Corporation' ] ||
        bookexport_java_error "$3 requires Oracle JDK $2. Found Java $bookexport_actual ($bookexport_vendor) at $1."
}
bookexport_validate_jdk "$BOOKEXPORT_BUILD_JAVA_HOME" 25 BOOKEXPORT_BUILD_JAVA_HOME
bookexport_validate_jdk "$BOOKEXPORT_TEST_JAVA_HOME" 27 BOOKEXPORT_TEST_JAVA_HOME

JAVA_HOME=$BOOKEXPORT_BUILD_JAVA_HOME
PATH=$JAVA_HOME/bin:$PATH
export BOOKEXPORT_BUILD_JAVA_HOME BOOKEXPORT_TEST_JAVA_HOME JAVA_HOME PATH

# Explicit properties take precedence over user Gradle properties.
set -- \
    "-Dorg.gradle.java.home=$JAVA_HOME" \
    '-Dorg.gradle.java.installations.fromEnv=BOOKEXPORT_BUILD_JAVA_HOME,BOOKEXPORT_TEST_JAVA_HOME' \
    '-Dorg.gradle.java.installations.paths=' \
    '-Dorg.gradle.java.installations.auto-detect=false' \
    '-Dorg.gradle.java.installations.auto-download=false' \
    "$@"
