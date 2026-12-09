#!/usr/bin/env bash
# Usage: scripts/nix-install-check.sh <flake reference> <binary> <expected --version prefix> <expected commit>
# Installs the flake into a fresh Nix profile and checks what was installed:
#   1. the flake reference must resolve to exactly the expected commit, so a release is never tested as main,
#   2. `<binary> --version` must start with the expected text, followed by a space or the end of the line.
set -euo pipefail

ref="$1"
binary="$2"
expected="$3"
commit="$4"

revision="$(nix flake metadata --json "$ref" | jq -r '.revision')"
if [ "$revision" != "$commit" ]; then
  echo "::error::${ref} resolves to ${revision}, not to the expected commit ${commit}"
  exit 1
fi
echo "${ref} is the commit ${revision}"

profile="$(mktemp -d)/profile"
nix profile install --profile "$profile" "$ref"

output="$("${profile}/bin/${binary}" --version)"
echo "$output"
case "$output" in
  "$expected" | "$expected "*) echo "the installed version matches: ${expected}" ;;
  *)
    echo "::error::the installed program prints '${output}', expected '${expected}'"
    exit 1
    ;;
esac
