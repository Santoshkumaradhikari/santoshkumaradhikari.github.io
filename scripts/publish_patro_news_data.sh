#!/usr/bin/env bash
set -euo pipefail
# Write only the separate data branch, never main. A delayed feed is visibly cached.
branch=patro-news-data
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
parent=''
if git ls-remote --exit-code --heads origin "refs/heads/$branch" >/dev/null; then
  git fetch --no-tags --depth=1 origin "refs/heads/$branch"
  parent=$(git rev-parse FETCH_HEAD)
  git show "$parent:latest.json" > "$dir/previous.json"
else
  rc=$?
  if [ "$rc" -ne 2 ]; then echo "Cannot verify existing data branch"; exit "$rc"; fi
  cp patro/news/initial.json "$dir/previous.json"
fi
python3 scripts/patro_news_refresh.py --previous "$dir/previous.json" --output "$dir/latest.json"
blob=$(git hash-object -w "$dir/latest.json")
tree=$(printf '100644 blob %s\tlatest.json\n' "$blob" | git mktree)
git config user.name 'github-actions[bot]'
git config user.email '41898282+github-actions[bot]@users.noreply.github.com'
if [ -n "$parent" ]; then new=$(printf 'Patro news snapshot\n' | git commit-tree "$tree" -p "$parent")
else new=$(printf 'Patro initial news snapshot\n' | git commit-tree "$tree"); fi
git push origin "$new:refs/heads/$branch"
echo "News snapshot published to $branch at $new"
