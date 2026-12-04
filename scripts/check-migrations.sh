#!/usr/bin/env bash
# Migrations are append-only: a migration already in master may never change,
# because the owner has already run it in the Supabase SQL Editor. This checks
# the current branch against a base (default origin/master):
#   - files under supabase/migrations may only be added, never changed, renamed or deleted;
#   - every migration is named YYYYMMDDHHMMSS_<what>.sql;
#   - a new migration sorts after every migration already in the base.
# Run: scripts/check-migrations.sh [base]   (CI runs it on pull requests)
set -euo pipefail
base="${1:-origin/master}"
dir="supabase/migrations"
status=0

if ! git rev-parse --verify --quiet "$base" >/dev/null; then
  echo "Base $base not found; fetch it first (git fetch origin master)." >&2
  exit 2
fi

while IFS=$'\t' read -r change path _; do
  [ -z "${change:-}" ] && continue
  if [ "$change" != "A" ]; then
    echo "ERROR: $path was changed ($change). Migrations already in $base are append-only: add a new migration instead." >&2
    status=1
  fi
done < <(git diff --name-status "$base"...HEAD -- "$dir")

for file in "$dir"/*.sql; do
  name="$(basename "$file")"
  if ! [[ "$name" =~ ^[0-9]{14}_[a-z0-9_]+\.sql$ ]]; then
    echo "ERROR: $name must be named YYYYMMDDHHMMSS_<what>.sql (lowercase, underscores)." >&2
    status=1
  fi
done

last_base="$(git ls-tree --name-only "$base" "$dir/" | xargs -r -n1 basename | sort | tail -1)"
while read -r path; do
  [ -z "$path" ] && continue
  name="$(basename "$path")"
  if [[ -n "$last_base" && ! "$name" > "$last_base" ]]; then
    echo "ERROR: new migration $name must sort after $last_base, the last one in $base." >&2
    status=1
  fi
done < <(git diff --name-only --diff-filter=A "$base"...HEAD -- "$dir")

[ "$status" -eq 0 ] && echo "Migrations OK: only new files, named and ordered correctly."
exit "$status"
