#!/usr/bin/env bash
# Measures how long the debug build takes after typical edits, to compare two versions of the
# project (CI's "Build time" workflow runs it on master and on a pull request, same machine).
#   scripts/build-time.sh <android-folder> <label> [runs]   prints "label<TAB>scenario<TAB>seconds" lines
# Scenarios (each edit is new every run, so nothing comes from a cache):
#   full     clean build of the whole app (assembleDebug)
#   screen   a change inside a screen file that other code cannot see (private function)
#   api      a change a screen's callers can see (new public function in the same file)
#   rule     a change inside a business rule (private function in domain/Money.kt)
#   design   a new public function in a shared design component (ui/design/Buttons.kt)
# Seconds are the median of [runs] runs (default 3). Never run it on the owner's PC: it builds
# many times in a row.
set -euo pipefail
dir="$(cd "$1" && pwd)"
label="$2"
runs="${3:-3}"
cd "$dir"
gradle=(./gradlew assembleDebug --no-build-cache --offline -q)
find_file() { find . -path ./build -prune -o -path "*/src/main/java/br/vendas/app/$1" -print | head -1; }
seconds() { local start end; start=$(date +%s.%N); "${gradle[@]}" > /dev/null; end=$(date +%s.%N); echo "$end - $start" | bc; }
median() { sort -n | awk '{a[NR]=$1} END {print a[int((NR+1)/2)]}'; }

# Warm up: downloads, the Gradle and Kotlin daemons and a first full build.
./gradlew assembleDebug --no-build-cache -q > /dev/null
./gradlew clean -q > /dev/null
printf '%s\tfull\t%s\n' "$label" "$(seconds)"

measure() { # scenario file template
  local file times=() n
  file="$(find_file "$2")"
  [ -n "$file" ] || { echo "no $2 in $dir" >&2; exit 1; }
  cp "$file" "$file.orig"
  for n in $(seq 1 "$runs"); do
    cp "$file.orig" "$file"
    printf '\n%s\n' "${3//N/$RANDOM$n}" >> "$file"
    times+=("$(seconds)")
  done
  mv "$file.orig" "$file"
  "${gradle[@]}" > /dev/null
  printf '%s\t%s\t%s\n' "$label" "$1" "$(printf '%s\n' "${times[@]}" | median)"
}

measure screen ui/reports/ReportsScreen.kt 'private fun buildTimeProbeN() = N'
measure api ui/reports/ReportsScreen.kt 'fun buildTimeProbeN() = N'
measure rule domain/Money.kt 'private fun buildTimeProbeN() = N'
measure design ui/design/Buttons.kt 'fun buildTimeProbeN() = N'
