#!/usr/bin/env bash
#
# Fetch the Pixel "Now Playing" music-detector model used by Android System Intelligence.
# The two files are Google proprietary firmware and are kept out of Git; they are pinned by
# size and SHA-256 and placed in a build-local bundle consumed by optional.mk.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TOP="${ANDROID_BUILD_TOP:-}"
if [ -z "$TOP" ]; then
    d="$SCRIPT_DIR"
    while [ "$d" != "/" ]; do
        if [ -f "$d/build/make/envsetup.sh" ]; then
            TOP="$d"
            break
        fi
        d="$(dirname "$d")"
    done
fi
if [ -z "$TOP" ]; then
    echo "[pudding-optional] Now Playing model: Android build top not found" >&2
    exit 1
fi

DEST="${PUDDING_NOWPLAYING_DIR:-$TOP/vendor/xiaomi/pudding-nowplaying/product/etc/firmware}"
REV="c17e31ec9950bfd3c54690047be31b03b45495cf"
BASE="https://raw.githubusercontent.com/TheMuppets/proprietary_vendor_google_barbet/$REV/proprietary/product/etc/firmware"

declare -A SHA256=(
    [music_detector.sound_model]="5472e7358178e598251476cf67d4d0b120d1b702611a470ad242163b266c0e67"
    [music_detector.descriptor]="dadf2cbd2978dce2f3832eafe6d6e1fbf4c777232c584666dc7e574c421f5989"
)

check_file() {
    local name="$1" path="$2"
    [ -f "$path" ] && [ "$(sha256sum "$path" | awk '{print $1}')" = "${SHA256[$name]}" ]
}

need_fetch=0
for name in music_detector.sound_model music_detector.descriptor; do
    if ! check_file "$name" "$DEST/$name"; then
        need_fetch=1
    fi
done
if [ "$need_fetch" -eq 0 ]; then
    exit 0
fi

if ! command -v curl >/dev/null 2>&1; then
    echo "[pudding-optional] Now Playing model: curl is required to fetch the Pixel model" >&2
    exit 1
fi

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
install -d "$DEST"
for name in music_detector.sound_model music_detector.descriptor; do
    if check_file "$name" "$DEST/$name"; then
        continue
    fi
    if ! curl -fsSL "$BASE/$name" -o "$tmp/$name"; then
        echo "[pudding-optional] Now Playing model: failed to download $name" >&2
        exit 1
    fi
    if [ "$(sha256sum "$tmp/$name" | awk '{print $1}')" != "${SHA256[$name]}" ]; then
        echo "[pudding-optional] Now Playing model: SHA-256 mismatch for $name" >&2
        exit 1
    fi
    mv "$tmp/$name" "$DEST/$name"
    echo "[pudding-optional] Now Playing model: installed $name"
done
