#!/usr/bin/env bash
# Prints the app's version and checks it has release notes, for the GitHub release.
#   scripts/release-version.sh          prints "name=<versionName>", "code=<versionCode>",
#                                       "notes=docs/releases/<versionName>.md" (GITHUB_OUTPUT lines)
# Fails when versionName is not x.y.z or docs/releases/<versionName>.md is missing or has
# no "# TAT <versionName>" title. CI runs it on every push, so a version bump without
# notes fails before it reaches master.
set -euo pipefail
gradle="android/app/build.gradle.kts"
name=$(sed -n 's/^ *versionName = "\([^"]*\)"$/\1/p' "$gradle" | awk 'NR == 1')
code=$(sed -n 's/^ *versionCode = \([0-9][0-9]*\)$/\1/p' "$gradle" | awk 'NR == 1')

if ! [[ "$name" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || [ -z "$code" ]; then
  echo "::error file=$gradle::Could not read versionName/versionCode (got '$name' / '$code')."
  exit 1
fi

notes="docs/releases/$name.md"
if [ ! -f "$notes" ]; then
  echo "::error file=$gradle::versionName is $name but $notes is missing. Add the release notes (in English, see docs/releases/README.md)."
  exit 1
fi
if [ "$(head -1 "$notes")" != "# TAT $name" ]; then
  echo "::error file=$notes,line=1::The first line must be '# TAT $name'."
  exit 1
fi

echo "name=$name"
echo "code=$code"
echo "notes=$notes"
