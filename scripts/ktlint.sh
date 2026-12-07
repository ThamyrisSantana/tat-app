#!/usr/bin/env bash
# Kotlin style check with ktlint, using the rules in android/.editorconfig.
#   scripts/ktlint.sh            check every .kt/.kts file under android/ (CI runs this)
#   scripts/ktlint.sh --format   fix what can be fixed automatically
#   scripts/ktlint.sh FILE...    check only these files (used by the Claude hook)
# Downloads the pinned ktlint jar from Maven Central once, checks its SHA-256,
# and keeps it in ~/.cache/tat (or $KTLINT_JAR if set). Needs Java 17+.
set -euo pipefail
version="1.8.0"
sha256="369ad2b789f95a011f807e1fcb690ccef80bd7cd014fd139e73ae82dcc0baeab"
jar="${KTLINT_JAR:-$HOME/.cache/tat/ktlint-cli-$version-all.jar}"
url="https://repo1.maven.org/maven2/com/pinterest/ktlint/ktlint-cli/$version/ktlint-cli-$version-all.jar"

if [ ! -f "$jar" ]; then
  mkdir -p "$(dirname "$jar")"
  curl -fsSL "$url" -o "$jar.tmp"
  echo "$sha256  $jar.tmp" | sha256sum -c --quiet - || { rm -f "$jar.tmp"; echo "ktlint download failed its checksum" >&2; exit 1; }
  mv "$jar.tmp" "$jar"
fi

format=()
if [ "${1:-}" = "--format" ]; then format=(--format); shift; fi
files=()
for f in "$@"; do files+=("$(realpath "$f")"); done
root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root/android"
if [ "${#files[@]}" -gt 0 ]; then
  exec java -jar "$jar" "${format[@]}" --relative "${files[@]}"
fi
# Every module (app, baselineprofile, core/*, feature/*) and the convention plugins in build-logic.
exec java -jar "$jar" "${format[@]}" --relative "**/src/**/*.kt" "**/*.kts" "!**/build/**"
