#!/usr/bin/env bash
# Compile the test sources from a fresh clone of a branch.
#
# This exists because a version string was once edited without git noticing (same file size, so the
# stat cache said clean), and the pushed build file pinned a Kotlin version that could not compile
# the tests at all. Every local build passed; a clean clone could not build. This script is the
# check that catches that, and it is cheap enough to run before anything release-shaped.
#
# Usage: scripts/check-clean-clone.sh [branch]     (default: the current branch)
set -euo pipefail

REPO="$(cd "$(dirname "$0")/.." && pwd)"
BRANCH="${1:-$(git -C "$REPO" rev-parse --abbrev-ref HEAD)}"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

echo "cloning $BRANCH into $WORK"
git clone -q --branch "$BRANCH" "$REPO" "$WORK/clone"

: "${JAVA_HOME:?set JAVA_HOME to a JDK 21}"
: "${ANDROID_HOME:?set ANDROID_HOME to an Android SDK with platform 36}"
GRADLE="${GRADLE:-gradle}"

echo "compiling the test sources from scratch"
( cd "$WORK/clone" && "$GRADLE" :app:compileDebugUnitTestKotlin \
    --max-workers=1 --no-daemon -Dorg.gradle.jvmargs=-Xmx700m )

echo "clean clone of $BRANCH compiles"
