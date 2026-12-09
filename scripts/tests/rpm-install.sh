#!/usr/bin/env bash
# Usage: scripts/tests/rpm-install.sh <source rpm> <version>
# Run as root inside a Fedora container. Builds the package from the source package, installs it,
# runs it and removes it again.
set -euo pipefail

srpm="$1"
version="$2"

ok() { echo "ok   $1"; }
fail() { echo "FAIL $1"; exit 1; }

dnf install -y -q rpm-build > /dev/null 2>&1
rpmbuild --rebuild --quiet "$srpm"
rpm="$(ls /root/rpmbuild/RPMS/noarch/javacrypt-"${version}"-1.*.noarch.rpm)"

test "$(rpm -qp --qf '%{NAME} %{VERSION} %{ARCH}' "$rpm")" = "javacrypt ${version} noarch" || fail "name, version and architecture"
ok "name, version and architecture"
rpm -qp --requires "$rpm" | grep -qx 'java-headless >= 1:17' || fail "the package requires java-headless >= 1:17"
ok "the package requires java-headless >= 1:17"
listing="$(rpm -qpl "$rpm")"
for file in /usr/bin/javacrypt /usr/share/java/javacrypt.jar; do
  grep -qx "$file" <<< "$listing" || fail "the package lacks ${file}"
done
grep -q '/licenses/javacrypt/LICENSE$' <<< "$listing" || fail "the package lacks the license"
ok "the package has the program, the jar and the license"

dnf install -y -q "$rpm" > /dev/null 2>&1
echo "Java from: $(rpm -q --whatprovides java-headless | sort -u | tr '\n' ' ')"
rpm -V javacrypt
ok "rpm -V finds no changes"

line="$(javacrypt --version)"
[[ "$line" == *"$version"* ]] || fail "--version names ${version} (${line})"
ok "--version names ${version} (${line})"

work="$(mktemp -d)"
cd "$work"
javacrypt -genkeys priv.key pub.key > /dev/null
head -c 3145745 /dev/urandom > plain.bin
javacrypt -encrypt pub.key plain.bin plain.enc > /dev/null
! cmp -s plain.bin plain.enc || fail "the encrypted file differs from the original"
javacrypt -decrypt priv.key plain.enc plain.dec > /dev/null
cmp plain.bin plain.dec || fail "decrypting gives back the original bytes"
ok "keys, encrypting and decrypting work"

printf '\xff' | dd of=plain.enc bs=1 seek=$(( $(stat -c %s plain.enc) - 5 )) conv=notrunc status=none
if javacrypt -decrypt priv.key plain.enc tampered.dec > /dev/null 2>&1; then fail "a changed file is refused"; fi
ok "a changed file is refused"

dnf remove -y -q javacrypt > /dev/null 2>&1
hash -r
! command -v javacrypt > /dev/null || fail "the program is still there after the removal"
test ! -e /usr/share/java/javacrypt.jar || fail "the jar is still there after the removal"
ok "the removal deletes the program and the jar"
