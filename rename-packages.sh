#!/usr/bin/env bash
# Renames Travel_Plan.* packages to travel_plan.* (Sonar rule S120) in every backend service.
# Run from anywhere inside the repo:  bash rename-packages.sh
set -euo pipefail

cd "$(git rev-parse --show-toplevel)/backend"

# git mv in two steps so the case-only rename also works on case-insensitive filesystems
mv2() { git mv "$1" "$1.tmp_rename" && git mv "$1.tmp_rename" "$2"; }

for svc in */; do
  svc=${svc%/}
  for kind in main test; do
    base="$svc/src/$kind/java"
    [ -d "$base/Travel_Plan" ] || continue

    mv2 "$base/Travel_Plan" "$base/travel_plan"

    # lowercase any sub-folder that still has capitals (e.g. Travel, Payment); deepest first
    mapfile -t dirs < <(find "$base/travel_plan" -depth -type d)
    for d in "${dirs[@]}"; do
      name=$(basename "$d"); lower=$(printf '%s' "$name" | tr 'A-Z' 'a-z')
      [ "$name" != "$lower" ] && mv2 "$d" "$(dirname "$d")/$lower"
    done
  done
done

# package / import / any fully qualified references in the sources
find . -name '*.java' -not -path '*/target/*' -print0 | xargs -0 sed -i \
  -e 's/Travel_Plan\./travel_plan./g' \
  -e 's/travel_plan\.Travel\b/travel_plan.travel/g' \
  -e 's/travel_plan\.Payment\b/travel_plan.payment/g'

echo "Done. Leftover references (should be empty):"
grep -rn "Travel_Plan" --include=*.java --include=*.yaml --include=*.yml --include=*.xml . | grep -v /target/ || true