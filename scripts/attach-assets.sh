#!/usr/bin/env bash
# Usage: scripts/attach-assets.sh <tag> <file>...
# Attaches the files to the release of the tag and creates the release if it does not exist.
# A file that is already attached is never replaced: a rebuilt file may differ in bytes,
# and the Homebrew formula and the WinGet manifests hold the checksum of the published one.
set -euo pipefail

tag="$1"
shift
repository="${GITHUB_REPOSITORY}"

# Only "release not found" means that there is no release. Any other failure must stop the job.
if ! published="$(gh release view "$tag" --repo "$repository" --json assets --jq '.assets[].name' 2>&1)"; then
  grep -qx "release not found" <<< "$published" || { echo "::error::could not read the release ${tag}: ${published}"; exit 1; }
  gh release create "$tag" --repo "$repository" --generate-notes
  published=""
fi

for file in "$@"; do
  name="$(basename "$file")"
  if grep -qxF "$name" <<< "$published"; then
    echo "::warning::${name} is already attached to ${tag} and is not replaced"
  else
    gh release upload "$tag" "$file" --repo "$repository"
  fi
done
