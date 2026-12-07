#!/usr/bin/env bash
# Static analysis with detekt (code smells, complexity, error handling, naming), using
# its default rules plus android/config/detekt/detekt.yml. Findings that existed when
# detekt was added are in android/config/detekt/detekt-baseline.xml; a new one fails.
#   scripts/detekt.sh                  check the Kotlin sources (CI runs this)
#   scripts/detekt.sh --baseline       rewrite the baseline (only to drop fixed findings)
# Downloads the pinned detekt CLI from Maven Central once, checks its SHA-256, and keeps
# it in ~/.cache/tat (or $DETEKT_JAR if set). Needs Java 17+. Runs without the Android
# build (light analysis, no type resolution), so it also works in the cloud container.
set -euo pipefail
version="2.0.0-alpha.7"
sha256="c28467b0cfb164007dbc8427f5246fc557b5c84e6e99b20a9831503144580ac6"
jar="${DETEKT_JAR:-$HOME/.cache/tat/detekt-cli-$version-all.jar}"
url="https://repo1.maven.org/maven2/dev/detekt/detekt-cli/$version/detekt-cli-$version-all.jar"

if [ ! -f "$jar" ]; then
  mkdir -p "$(dirname "$jar")"
  curl -fsSL "$url" -o "$jar.tmp"
  echo "$sha256  $jar.tmp" | sha256sum -c --quiet - || { rm -f "$jar.tmp"; echo "detekt download failed its checksum" >&2; exit 1; }
  mv "$jar.tmp" "$jar"
fi

root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root/android"
# The source folders of every module (app, baselineprofile, core/*, feature/*, build-logic).
input="$(find . -path ./build -prune -o -path '*/build' -prune -o -type d -path '*/src/*/java' -print -o -type d -path '*/src/main/kotlin' -print | sed 's|^\./||' | sort | paste -sd: -)"
args=(
  --build-upon-default-config
  --config config/detekt/detekt.yml
  --baseline config/detekt/detekt-baseline.xml
  --analysis-mode light
  --input "$input"
  --base-path "$root"
)
if [ "${1:-}" = "--baseline" ]; then
  exec java -jar "$jar" "${args[@]}" --create-baseline
fi
mkdir -p build/reports/detekt
exec java -jar "$jar" "${args[@]}" --report html:build/reports/detekt/detekt.html --report sarif:build/reports/detekt/detekt.sarif
