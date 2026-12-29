#!/bin/bash
#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

# Applies patches/<project path>/*.patch to the ROM source tree (git am), once.
# A project whose patch directory contains a .optional file is skipped when the
# project is not part of the ROM tree. Run by vendorsetup.sh at envsetup; --check only reports.

set -u

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PATCHES_DIR="${SCRIPT_DIR}/patches"
TOP="${ANDROID_BUILD_TOP:-$(cd "${SCRIPT_DIR}/../../.." && pwd)}"
MODE="${1:-apply}"

case "$MODE" in
    --check|-c) MODE="check" ;;
    apply|--apply|-a) MODE="apply" ;;
    *)
        echo "[!] pudding-optional: Unknown option '$MODE' (expected apply or --check)" >&2
        exit 2
        ;;
esac

if [ ! -d "$PATCHES_DIR" ]; then
    echo "[!] WARNING: pudding-optional: Patches directory missing at $PATCHES_DIR" >&2
    exit 1
fi

patch_subject() {
    git mailinfo /dev/null /dev/null < "$1" 2>/dev/null | sed -n 's/^Subject: //p'
}

is_applied() {
    local repo="$1" patch="$2" subject
    if git -C "$repo" apply --check -R "$patch" 2>/dev/null; then
        return 0
    fi
    subject="$(patch_subject "$patch")"
    [ -n "$subject" ] || return 1
    git -C "$repo" log -n 100 --format=%s 2>/dev/null | grep -Fqx "$subject"
}

printf '>> pudding-optional :: source patches (%s)\n' "$MODE"

applied_count=0
unapplied_count=0
failed_count=0
skipped_count=0

while IFS= read -r patch; do
    [ -z "$patch" ] && continue
    rel="${patch#"${PATCHES_DIR}"/}"
    repo_rel="$(dirname "$rel")"
    repo="${TOP}/${repo_rel}"
    name="$(basename "$patch")"

    if ! git -C "$repo" rev-parse --git-dir > /dev/null 2>&1; then
        if [ -f "$PATCHES_DIR/$repo_rel/.optional" ]; then
            printf '  [--]  %-18s  %-17s  %s\n' "$repo_rel" "Skipped (absent)" "$name"
            skipped_count=$((skipped_count + 1))
            continue
        fi
        printf '  [!]   %-18s  %-17s  %s\n' "$repo_rel" "Not a git repo" "$name" >&2
        failed_count=$((failed_count + 1))
        continue
    fi

    if is_applied "$repo" "$patch"; then
        printf '  [OK]  %-18s  %-17s  %s\n' "$repo_rel" "Already applied" "$name"
        applied_count=$((applied_count + 1))
        continue
    fi

    if [ "$MODE" = "check" ]; then
        printf '  [!]   %-18s  %-17s  %s\n' "$repo_rel" "Patch NOT applied" "$name" >&2
        unapplied_count=$((unapplied_count + 1))
        continue
    fi

    if git -C "$repo" am -3 -q "$patch" > /dev/null 2>&1; then
        printf '  [+]   %-18s  %-17s  %s\n' "$repo_rel" "Applied" "$name"
        applied_count=$((applied_count + 1))
    else
        git -C "$repo" am --abort > /dev/null 2>&1 || true
        printf '  [!]   %-18s  %-17s  %s\n' "$repo_rel" "Failed to apply" "$name" >&2
        failed_count=$((failed_count + 1))
    fi
done < <(find "$PATCHES_DIR" -type f -name '*.patch' | sort)

active_count=$((applied_count + unapplied_count + failed_count))
skip_note=""
[ "$skipped_count" -gt 0 ] && skip_note=", $skipped_count skipped"

if [ "$MODE" = "check" ]; then
    if [ "$unapplied_count" -gt 0 ] || [ "$failed_count" -gt 0 ]; then
        printf '>> Warning: %s/%s applied, %s unapplied, %s failed%s\n' \
            "$applied_count" "$active_count" "$unapplied_count" "$failed_count" "$skip_note" >&2
        exit 1
    fi
    printf '>> Done: %s/%s applied%s\n' "$applied_count" "$active_count" "$skip_note"
    exit 0
fi

if [ "$failed_count" -gt 0 ]; then
    printf '>> Warning: %s/%s applied, %s failed%s\n' \
        "$applied_count" "$active_count" "$failed_count" "$skip_note" >&2
    exit 1
fi

printf '>> Done: %s/%s applied%s\n' "$applied_count" "$active_count" "$skip_note"
exit 0
