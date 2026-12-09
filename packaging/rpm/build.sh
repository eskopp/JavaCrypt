#!/usr/bin/env bash
# Usage: packaging/rpm/build.sh <version> <jar> <output directory>
# Builds javacrypt-<version>-1.src.rpm from the jar JavaCrypt-jdk17.jar of a release. Needs rpmbuild.
# Run from the repository root.
set -euo pipefail

version="$1"
jar="$2"
out="$3"

top="$(mktemp -d)"
mkdir -p "${top}/SOURCES" "${top}/SPECS" "$out"
cp "$jar" "${top}/SOURCES/JavaCrypt-jdk17.jar"
cp LICENSE Readme.md "${top}/SOURCES/"
sed "s/@VERSION@/${version}/g" packaging/rpm/javacrypt.spec > "${top}/SPECS/javacrypt.spec"

# Without dist the file name is the same for every Fedora version. Copr sets it again for each build.
rpmbuild -bs --quiet --define "_topdir ${top}" --define "dist %{nil}" "${top}/SPECS/javacrypt.spec"
cp "${top}"/SRPMS/*.src.rpm "$out/"
ls "$out"/javacrypt-"${version}"-1.src.rpm
