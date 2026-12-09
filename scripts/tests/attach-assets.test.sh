#!/usr/bin/env bash
# Tests for scripts/attach-assets.sh with a stub of gh. Run from the repository root.
set -euo pipefail

root="$(pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failures=0
mkdir -p "$work/bin"

# MODE: exists | none | apifail
cat > "$work/bin/gh" <<'STUB'
#!/usr/bin/env bash
echo "$*" >> "$WORK/calls"
case "$1 $2" in
  "release view")
    case "$MODE" in
      exists) echo "a.zip" ;;
      none) echo "release not found"; exit 1 ;;
      apifail) echo "HTTP 502"; exit 1 ;;
    esac ;;
esac
STUB
chmod +x "$work/bin/gh"

run() {
  : > "$work/calls"
  PATH="$work/bin:$PATH" WORK="$work" MODE="$1" GITHUB_REPOSITORY=eskopp/JavaCrypt "$root/scripts/attach-assets.sh" v1 a.zip b.zip > "$work/out" 2>&1 || return 1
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

run exists
check "an attached file is not uploaded again" 0 "$(called 'upload v1 a.zip')"
check "a missing file is uploaded" 1 "$(called 'upload v1 b.zip')"
check "an existing release is not created again" 0 "$(called 'release create')"

run none
check "a missing release is created" 1 "$(called 'release create')"
check "all files are uploaded to a new release" 2 "$(called 'release upload')"

if run apifail; then
  check "an API error stops the script" fails passes
else
  check "an API error does not create or upload anything" 0 "$(( $(called 'release create') + $(called 'release upload') ))"
fi

[ "$failures" -eq 0 ] || { echo "$failures check(s) failed"; exit 1; }
echo "all checks passed"
