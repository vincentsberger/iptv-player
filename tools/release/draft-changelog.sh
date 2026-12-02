#!/usr/bin/env bash
# Grundlage für den nächsten Eintrag in CHANGELOG.md: alle seit dem letzten Versions-Tag gemergten PRs mit Label und Text.
# Claude entwirft daraus den Eintrag in Nutzersprache (je Gerät Neu/Verbessert/Behoben), Vincent gibt ihn frei.
#
# Aufruf:  tools/release/draft-changelog.sh [<voriger Tag>]   (Standard: letzter Tag „v*“ vor HEAD)
set -euo pipefail

prev="${1:-$(git describe --tags --abbrev=0 --match 'v*' HEAD)}"
since=$(git log -1 --format=%cI "$prev")
echo "# PRs seit $prev ($since)"
echo
gh pr list --state merged --base master --limit 100 --search "merged:>$since" \
  --json number,title,labels,body \
  -q '.[] | "## #\(.number) \(.title) [\(.labels | map(.name) | join(", "))]\n\n\(.body)\n"'
