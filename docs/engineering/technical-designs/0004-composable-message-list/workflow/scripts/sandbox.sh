#!/usr/bin/env bash
# Usage: sandbox.sh <chunk> <base-ref> <dir>
# Creates an isolated clone for one chunk: no remotes, no gh auth, no default device.
# Every command an agent runs there starts with `source <dir>/.sandbox.env &&` (role files say so), or the
# agent's harness is launched with that environment exported.
set -euo pipefail

chunk=$1 base=$2 dir=$3
repo=$(git rev-parse --show-toplevel)

[[ -e $dir ]] && { echo "sandbox: $dir exists" >&2; exit 1; }

git clone --quiet --no-checkout "$repo" "$dir"
git -C "$dir" checkout --quiet -b "$chunk" "$(git -C "$repo" rev-parse "$base")"
git -C "$dir" remote remove origin
git -C "$dir" config core.hooksPath /dev/null
# An empty helper resets the inherited list, so the keychain can't authenticate a push to an explicit URL.
git -C "$dir" config credential.helper ""

main_root=$(dirname "$(git -C "$repo" rev-parse --path-format=absolute --git-common-dir)")
for f in local.properties; do
    [[ -f $main_root/$f ]] && cp "$main_root/$f" "$dir/$f"
done

mkdir -p "$dir/.sandbox/gh"
cat > "$dir/.sandbox.env" <<EOF
export GH_CONFIG_DIR="$dir/.sandbox/gh"
export GH_TOKEN=
export GITHUB_TOKEN=
export GIT_TERMINAL_PROMPT=0
export GIT_ASKPASS=/usr/bin/false
export ANDROID_SERIAL=no-device-lease-an-emulator
EOF
printf '.sandbox/\n.sandbox.env\nlocal.properties\n' >> "$dir/.git/info/exclude"

echo "sandbox: $dir on $chunk at $(git -C "$dir" rev-parse --short HEAD)"
