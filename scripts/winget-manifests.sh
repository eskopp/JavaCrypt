#!/usr/bin/env bash
# Usage: scripts/winget-manifests.sh <version> <directory with the Windows zip files> <output directory>
# Writes the three WinGet manifest files of a release. The checksums are those of the zip files in the directory,
# which must be the files downloaded from the release. The x64 package is required, the arm64 package is optional.
set -euo pipefail

version="$1"
zips="$2"
out="$3"

id="Eskopp.JavaCrypt"
repository="eskopp/JavaCrypt"
base="${WINGET_BASE_URL:-https://github.com/${repository}/releases/download/v${version}}"
schema="https://aka.ms/winget-manifest"
manifest_version="1.10.0"

package() {
  echo "JavaCrypt-${version}-windows-$1"
}

checksum() {
  local file="${zips}/$(package "$1").zip"
  [ -f "$file" ] || return 1
  sha256sum "$file" | cut -d' ' -f1 | tr 'a-f' 'A-F'
}

sum_x64="$(checksum x64)" || { echo "the x64 package is missing in ${zips}" >&2; exit 1; }
sum_arm64="$(checksum arm64)" || sum_arm64=""

mkdir -p "$out"

cat > "${out}/${id}.yaml" <<VERSION
# yaml-language-server: \$schema=${schema}.version.${manifest_version}.schema.json

PackageIdentifier: ${id}
PackageVersion: ${version}
DefaultLocale: en-US
ManifestType: version
ManifestVersion: ${manifest_version}
VERSION

cat > "${out}/${id}.locale.en-US.yaml" <<LOCALE
# yaml-language-server: \$schema=${schema}.defaultLocale.${manifest_version}.schema.json

PackageIdentifier: ${id}
PackageVersion: ${version}
PackageLocale: en-US
Publisher: Erik Skopp
PackageName: JavaCrypt
PackageUrl: https://github.com/${repository}
License: MIT
LicenseUrl: https://github.com/${repository}/blob/v${version}/LICENSE
ShortDescription: Command-line tool for file encryption with AES-256-GCM and RSA-3072
Description: A demo for file encryption and decryption on the command line. It is a school project and not meant to protect real data.
Tags:
- encryption
- cryptography
- command-line
ManifestType: defaultLocale
ManifestVersion: ${manifest_version}
LOCALE

{
  cat <<HEAD
# yaml-language-server: \$schema=${schema}.installer.${manifest_version}.schema.json

PackageIdentifier: ${id}
PackageVersion: ${version}
InstallerType: zip
NestedInstallerType: portable
Installers:
- Architecture: x64
  InstallerUrl: ${base}/$(package x64).zip
  InstallerSha256: ${sum_x64}
  NestedInstallerFiles:
  - RelativeFilePath: $(package x64)/JavaCrypt.exe
    PortableCommandAlias: javacrypt
HEAD
  if [ -n "$sum_arm64" ]; then
    cat <<ARM
- Architecture: arm64
  InstallerUrl: ${base}/$(package arm64).zip
  InstallerSha256: ${sum_arm64}
  NestedInstallerFiles:
  - RelativeFilePath: $(package arm64)/JavaCrypt.exe
    PortableCommandAlias: javacrypt
ARM
  fi
  cat <<TAIL
ManifestType: installer
ManifestVersion: ${manifest_version}
TAIL
} > "${out}/${id}.installer.yaml"
