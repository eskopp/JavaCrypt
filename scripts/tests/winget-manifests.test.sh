#!/usr/bin/env bash
# Tests for scripts/winget-manifests.sh. Run from the repository root.
set -euo pipefail

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0

check() {
  if [ "$2" = "$3" ]; then
    echo "ok   $1"
  else
    echo "FAIL $1: expected [$2], got [$3]"
    failures=$((failures + 1))
  fi
}

contains() {
  grep -qF -- "$2" "$1" && echo yes || echo no
}

mkdir "$work/zips"
echo x64 > "$work/zips/JavaCrypt-1.2.3-windows-x64.zip"
echo arm > "$work/zips/JavaCrypt-1.2.3-windows-arm64.zip"
sum_x64="$(sha256sum "$work/zips/JavaCrypt-1.2.3-windows-x64.zip" | cut -d' ' -f1 | tr 'a-f' 'A-F')"
sum_arm="$(sha256sum "$work/zips/JavaCrypt-1.2.3-windows-arm64.zip" | cut -d' ' -f1 | tr 'a-f' 'A-F')"

scripts/winget-manifests.sh 1.2.3 "$work/zips" "$work/out"
installer="$work/out/Eskopp.JavaCrypt.installer.yaml"

check "the three files are written" 3 "$(ls "$work/out" | wc -l)"
check "the installer has the x64 checksum of the file" yes "$(contains "$installer" "InstallerSha256: ${sum_x64}")"
check "the installer has the arm64 checksum of the file" yes "$(contains "$installer" "InstallerSha256: ${sum_arm}")"
check "the installer has the release URL" yes "$(contains "$installer" 'releases/download/v1.2.3/JavaCrypt-1.2.3-windows-x64.zip')"
check "the installer names the launcher in the folder of the zip" yes "$(contains "$installer" 'RelativeFilePath: JavaCrypt-1.2.3-windows-x64/JavaCrypt.exe')"
check "the command is javacrypt" yes "$(contains "$installer" 'PortableCommandAlias: javacrypt')"
check "every file has the same version" 3 "$(grep -l '^PackageVersion: 1.2.3$' "$work"/out/*.yaml | wc -l)"
check "the manifests have a schema header" 3 "$(grep -l 'yaml-language-server: \$schema=https://aka.ms/winget-manifest' "$work"/out/*.yaml | wc -l)"

if command -v python3 > /dev/null && python3 -c 'import yaml' 2> /dev/null; then
  for file in "$work"/out/*.yaml; do
    python3 -c 'import sys, yaml; yaml.safe_load(open(sys.argv[1]))' "$file" || { echo "FAIL $file is not valid YAML"; failures=$((failures + 1)); }
  done
  check "the installer lists two architectures" 2 "$(python3 -c 'import sys, yaml; print(len(yaml.safe_load(open(sys.argv[1]))["Installers"]))' "$installer")"
fi

rm "$work/zips/JavaCrypt-1.2.3-windows-arm64.zip"
scripts/winget-manifests.sh 1.2.3 "$work/zips" "$work/out-x64"
check "without the arm64 package the installer has only x64" 1 "$(grep -c 'Architecture:' "$work/out-x64/Eskopp.JavaCrypt.installer.yaml")"

rm "$work/zips/JavaCrypt-1.2.3-windows-x64.zip"
if scripts/winget-manifests.sh 1.2.3 "$work/zips" "$work/out-none" 2> /dev/null; then
  check "a missing x64 package is an error" fails passes
fi

[ "$failures" -eq 0 ] || { echo "$failures check(s) failed"; exit 1; }
echo "all checks passed"
