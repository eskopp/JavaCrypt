#!/usr/bin/env bash
# Tests for scripts/winget-submit.sh with a stub of gh. Run from the repository root.
set -euo pipefail

root="$(pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0
mkdir -p "$work/bin"

# MODE: new | has | newer | older | open | apifail. The stub writes every call to $work/calls.
cat > "$work/bin/gh" <<'STUB'
#!/usr/bin/env bash
echo "$*" >> "$WORK/calls"
case "$1" in
  api)
    case "$*" in
      *"-X PUT"*|*"-X DELETE"*|*"git/refs "*) ;;
      *"/contents/manifests/"*)
        case "$MODE" in
          new) echo "Not Found"; exit 1 ;;
          apifail) echo "HTTP 502"; exit 1 ;;
          has) printf '0.1.0\n1.0.0\n' ;;
          newer) printf '0.1.0\n2.0.0\n' ;;
          older) printf '0.1.0\n' ;;
          open) printf '0.1.0\n' ;;
        esac ;;
      *"git/ref/heads/master"*) echo "abc123" ;;
    esac ;;
  pr)
    case "$2" in
      list) [ "$MODE" = open ] && echo "#7 New package: Eskopp.JavaCrypt version 1.0.0" || true ;;
      create) echo "https://github.com/microsoft/winget-pkgs/pull/1" ;;
    esac ;;
esac
STUB
chmod +x "$work/bin/gh"

make_manifests() {
  local dir="$1" version="$2"
  mkdir -p "$dir"
  for suffix in "" ".installer" ".locale.en-US"; do
    printf 'PackageIdentifier: Eskopp.JavaCrypt\nPackageVersion: %s\nManifestVersion: 1.10.0\n' "$version" > "${dir}/Eskopp.JavaCrypt${suffix}.yaml"
  done
}

run() {
  local mode="$1" version="$2"
  : > "$work/calls"
  make_manifests "$work/m-${version}" "$version"
  PATH="$work/bin:$PATH" WORK="$work" MODE="$mode" "$root/scripts/winget-submit.sh" Eskopp.JavaCrypt "$version" "$work/m-${version}" > "$work/out" 2>&1 || status=$?
  return "${status:-0}"
}

check() {
  if [ "$2" = "$3" ]; then
    echo "ok   $1"
  else
    echo "FAIL $1: expected [$2], got [$3]"
    failures=$((failures + 1))
  fi
}

called() { grep -c -- "$1" "$work/calls" || true; }

run new 1.0.0 || cat "$work/out"
check "a new package opens a pull request" 1 "$(called 'pr create')"
check "a new package is titled New package" 1 "$(called 'pr create.*New package: Eskopp.JavaCrypt version 1.0.0')"
check "the manifests go to the path of the package" 3 "$(called 'contents/manifests/e/Eskopp/JavaCrypt/1.0.0/')"

run older 1.0.0 || true
check "a newer version is titled Update" 1 "$(called 'pr create.*Update: Eskopp.JavaCrypt to 1.0.0')"

run has 1.0.0 || true
check "a version that is already there opens nothing" 0 "$(called 'pr create')"

run newer 1.0.0 || true
check "a downgrade opens nothing" 0 "$(called 'pr create')"

run open 1.0.0 || true
check "an open pull request for the package opens nothing" 0 "$(called 'pr create')"

run new 1.0.0-rc.1 || true
check "a prerelease opens nothing" 0 "$(called 'pr create')"
check "a prerelease does not even ask the repository" 0 "$(called 'api')"

if run apifail 1.0.0; then
  check "an API error is not taken for a new package" "fails" "passes"
else
  check "an API error is not taken for a new package" 0 "$(called 'pr create')"
fi

: > "$work/calls"
make_manifests "$work/dry" 1.0.0
PATH="$work/bin:$PATH" WORK="$work" MODE=new DRY_RUN=1 "$root/scripts/winget-submit.sh" Eskopp.JavaCrypt 1.0.0 "$work/dry" > /dev/null
check "a dry run changes nothing" 0 "$(( $(called 'pr create') + $(called 'PUT') + $(called 'git/refs') ))"

make_manifests "$work/bad" 1.0.0
sed -i 's/PackageVersion: 1.0.0/PackageVersion: 1.0.1/' "$work/bad/Eskopp.JavaCrypt.locale.en-US.yaml"
if PATH="$work/bin:$PATH" WORK="$work" MODE=new "$root/scripts/winget-submit.sh" Eskopp.JavaCrypt 1.0.0 "$work/bad" > /dev/null 2>&1; then
  check "manifests with different versions are refused" "fails" "passes"
fi
make_manifests "$work/mixed" 1.0.0
sed -i 's/1.10.0/1.12.0/' "$work/mixed/Eskopp.JavaCrypt.installer.yaml"
if PATH="$work/bin:$PATH" WORK="$work" MODE=new "$root/scripts/winget-submit.sh" Eskopp.JavaCrypt 1.0.0 "$work/mixed" > /dev/null 2>&1; then
  check "manifests with different ManifestVersions are refused" "fails" "passes"
fi
rm "$work/bad/Eskopp.JavaCrypt.yaml"
if PATH="$work/bin:$PATH" WORK="$work" MODE=new "$root/scripts/winget-submit.sh" Eskopp.JavaCrypt 1.0.0 "$work/bad" > /dev/null 2>&1; then
  check "a missing manifest file is refused" "fails" "passes"
fi

[ "$failures" -eq 0 ] || { echo "$failures check(s) failed"; exit 1; }
echo "all checks passed"
