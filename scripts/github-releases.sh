#!/usr/bin/env bash
# Creates the GitHub release of every version in docs/releases/ that has no tag yet.
# Each tag v<version> goes on the commit that first set versionName to that version in
# android/app/build.gradle.kts (the bump commit), so older versions can be added later too.
# The current versionName is marked latest. Needs full history (fetch-depth: 0), GH_TOKEN
# with contents: write, and GITHUB_REPOSITORY. Run by .github/workflows/github-release.yml.
#   scripts/github-releases.sh [--dry-run]
set -euo pipefail
dry=false
[ "${1:-}" = "--dry-run" ] && dry=true
repo="${GITHUB_REPOSITORY:-ThamyrisSantana/tat-app}"
gradle="android/app/build.gradle.kts"
current=$(sed -n 's/^ *versionName = "\([^"]*\)"$/\1/p' "$gradle" | awk 'NR == 1')
tmp=$(mktemp)
trap 'rm -f "$tmp"' EXIT

for version in $(ls docs/releases | sed -n 's/^\([0-9][0-9.]*\)\.md$/\1/p' | sort -V); do
  tag="v$version"
  notes="docs/releases/$version.md"
  if git rev-parse -q --verify "refs/tags/$tag" >/dev/null \
    || git ls-remote --exit-code --tags origin "refs/tags/$tag" >/dev/null 2>&1; then
    echo "$tag: already released"
    continue
  fi
  if [ "$(head -1 "$notes")" != "# TAT $version" ]; then
    echo "::error file=$notes,line=1::The first line must be '# TAT $version'."
    exit 1
  fi
  sha=$(git log --reverse --format=%H -S"versionName = \"$version\"" -- "$gradle" | awk 'NR == 1')
  if [ -z "$sha" ]; then
    echo "::warning file=$notes::No commit sets versionName to $version yet; skipped."
    continue
  fi
  latest=false
  [ "$version" = "$current" ] && latest=true
  echo "$tag: on ${sha:0:7} (latest: $latest)"
  $dry && continue
  tail -n +2 "$notes" > "$tmp"
  gh release create "$tag" --repo "$repo" --target "$sha" --title "TAT $version" \
    --notes-file "$tmp" --latest="$latest"
  if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
    echo "- Released [$tag](${GITHUB_SERVER_URL:-https://github.com}/$repo/releases/tag/$tag)" >> "$GITHUB_STEP_SUMMARY"
  fi
done
