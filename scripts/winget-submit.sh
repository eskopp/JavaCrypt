#!/usr/bin/env bash
# Usage: scripts/winget-submit.sh <PackageIdentifier> <version> <manifest directory>
# Submits the three manifest files of a release to microsoft/winget-pkgs as a pull request from the fork.
# Environment: GH_TOKEN (a token that may write to the fork and open pull requests), DRY_RUN=1 to only check.
# It does nothing if the version is already there, if a newer one is, if the version is a prerelease,
# or if there is already an open pull request for the package. It stops with an error if the manifests disagree.
set -euo pipefail

id="$1"
version="$2"
dir="$3"
upstream="${UPSTREAM:-microsoft/winget-pkgs}"
fork="${FORK:-eskopp/winget-pkgs}"
branch="${id}-${version}"

files=("${id}.yaml" "${id}.installer.yaml" "${id}.locale.en-US.yaml")

for file in "${files[@]}"; do
  [ -f "${dir}/${file}" ] || { echo "::error::${dir}/${file} is missing"; exit 1; }
  grep -qx "PackageIdentifier: ${id}" "${dir}/${file}" || { echo "::error::${file} has another PackageIdentifier"; exit 1; }
  grep -qx "PackageVersion: ${version}" "${dir}/${file}" || { echo "::error::${file} has another PackageVersion"; exit 1; }
done
[ "$(cat "${dir}"/*.yaml | grep -c '^ManifestVersion:')" -eq 3 ] || { echo "::error::expected three manifest files"; exit 1; }
[ "$(cat "${dir}"/*.yaml | grep '^ManifestVersion:' | sort -u | wc -l)" -eq 1 ] || { echo "::error::the manifests have different ManifestVersions"; exit 1; }

if [[ "$version" == *-* ]]; then
  echo "::notice::${version} is a prerelease, it is not submitted to the WinGet repository"
  exit 0
fi

publisher="${id%%.*}"
name="${id#*.}"
first="$(tr '[:upper:]' '[:lower:]' <<< "${publisher:0:1}")"
path="manifests/${first}/${publisher}/${name}"

# 404 means that the package is new. Any other failure must not be taken for "new".
if ! listing="$(gh api "repos/${upstream}/contents/${path}" --jq '.[].name' 2>&1)"; then
  grep -q "Not Found" <<< "$listing" || { echo "::error::could not read ${upstream}: ${listing}"; exit 1; }
  listing=""
fi
if grep -qxF "$version" <<< "$listing"; then
  echo "${id} ${version} is already in ${upstream}"
  exit 0
fi
newest="$(printf '%s\n' "$listing" "$version" | grep -v '^$' | sort -V | tail -n 1)"
if [ "$newest" != "$version" ]; then
  echo "::notice::${id} ${newest} is in ${upstream}, which is newer than ${version}, nothing to do"
  exit 0
fi

open="$(gh pr list --repo "$upstream" --state open --search "\"${id}\" in:title" --json number,title --jq '.[] | "#\(.number) \(.title)"')"
if [ -n "$open" ]; then
  echo "::notice::there is already an open pull request for ${id}: ${open}"
  exit 0
fi

if [ "$listing" = "" ]; then
  title="New package: ${id} version ${version}"
else
  title="Update: ${id} to ${version}"
fi

if [ "${DRY_RUN:-0}" = 1 ]; then
  echo "dry run: would open '${title}' from ${fork}:${branch} with ${path}/${version}"
  exit 0
fi

base_sha="$(gh api "repos/${upstream}/git/ref/heads/master" --jq .object.sha)"
# A branch of an earlier try without a pull request is ours and is replaced
gh api -X DELETE "repos/${fork}/git/refs/heads/${branch}" > /dev/null 2>&1 || true
gh api "repos/${fork}/git/refs" -f ref="refs/heads/${branch}" -f sha="$base_sha" > /dev/null

for file in "${files[@]}"; do
  gh api -X PUT "repos/${fork}/contents/${path}/${version}/${file}" \
    -f message="${title}" -f branch="$branch" -f content="$(base64 -w0 "${dir}/${file}")" > /dev/null
done

body="${title}

The manifests are generated from the files of the release ${version} of the project and have the checksums of the published files. They were validated with \`winget validate\`${RUN_URL:+ and installed with \`winget install --manifest\` in ${RUN_URL}}."
gh pr create --repo "$upstream" --head "${fork%%/*}:${branch}" --base master --title "$title" --body "$body"
