#!/usr/bin/env bash
# Signed release build, tuned for the small build box this project is built on (2 GB RAM, 2 CPUs,
# no swap) and resumable: an interrupted invocation is simply run again until the APK appears.
#
# Why the loop: on that box an invocation can be cut short while R8 is running. Every step before
# R8 is up-to-date on the next run, so repeating the same command finishes the build. Do not pass
# -Dorg.gradle.jvmargs on the command line - an oversized heap gets the whole container OOM-killed
# (there is no swap), which is what took the box down on 2026-01-01. gradle.properties owns the
# heap settings for exactly that reason.
set -uo pipefail
cd "$(dirname "$0")/.."

: "${JAVA_HOME:=$HOME/tc/jdk21}"
: "${ANDROID_HOME:=$HOME/tc/sdk}"
export JAVA_HOME ANDROID_HOME
GRADLE="${GRADLE:-$HOME/tc/gradle-8.13/bin/gradle}"
APK="app/build/outputs/apk/release/app-release.apk"

attempts="${1:-6}"
# The attempts count is this script's own argument: passing it on through "$@" made Gradle fail
# with "task not found", and the loop then reported no APK for a build that never started.
shift || true
# Start from no APK at all: a leftover from an earlier build otherwise reports success for a build
# that failed, which is how a stale artifact once looked like a fresh one.
rm -f "$APK"
for i in $(seq 1 "$attempts"); do
  echo "== attempt $i of $attempts"
  "$GRADLE" :app:assembleRelease --max-workers=1 --console=plain "$@" 2>&1 | grep -vE "^WARNING: R8" | tail -20
  gradle_status=${PIPESTATUS[0]}
  if [ -f "$APK" ]; then
    echo "== built: $APK ($(stat -c%s "$APK") bytes)"
    exit 0
  fi
  echo "== attempt $i failed (gradle exit $gradle_status)" >&2
done
echo "== no APK after $attempts attempts; run again, the work so far is cached" >&2
exit 1
