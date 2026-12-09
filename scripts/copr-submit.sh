#!/usr/bin/env bash
# Usage: scripts/copr-submit.sh <project> <source rpm>
# Run where copr-cli is installed and ~/.config/copr holds the configuration. Builds the package for
# Fedora 44 and 45 on x86_64 and aarch64, waits for the result and checks that every build succeeded.
set -euo pipefail

project="$1"
srpm="$2"

output="$(copr-cli build --nowait \
  -r fedora-44-x86_64 -r fedora-44-aarch64 -r fedora-45-x86_64 -r fedora-45-aarch64 \
  "$project" "$srpm")"
echo "$output"
ids="$(sed -n 's/^Created builds: //p' <<< "$output")"
[ -n "$ids" ] || { echo "::error::copr-cli did not report a build"; exit 1; }

failed=0
for id in $ids; do
  copr-cli watch-build "$id" || true
  state="$(copr-cli status "$id")"
  echo "build ${id}: ${state}"
  [ "$state" = succeeded ] || { echo "::error::Copr build ${id} is ${state}, see https://copr.fedorainfracloud.org/coprs/build/${id}/"; failed=1; }
done
exit "$failed"
