# Xiaomi 17 (pudding) optional features

Optional feature pack for the Xiaomi 17 (`pudding`) on Android 17. It contains the
XiaomiParts control app and the optional system integration for charging, display, touch and
haptics. The stock firmware baseline is HyperOS **OS4.0.4.0.XPCEUXM**.

This repository is intentionally separate from the device trees: the device tree includes it
with `inherit-product-if-exists`, so a build without this repository stays unchanged, while
syncing it enables the feature pack. `lineage.xml` in `local_manifests_pudding` includes the
project; remove that entry (or leave the directory out of the source tree) for a clean build
without the pack.

## Branches

The optional pack follows the same branch structure as the device trees:

- `lineage-24.0` — generic optional features shared by LineageOS 24.0, PixelOS 17 and
  Neoteric-OS 5.0. New generic optionals are added here; the branch is append-only.
- `seventeen` — PixelOS 17 additions on top of `lineage-24.0` (Now Playing and music
  recognition, including the frameworks/base and vendor/custom patches).
- `cnb` — Neoteric-OS 5.0 adjustments on top of `lineage-24.0` (it does not ship the
  Lineage Health/PowerShare provider sources, so those optional providers are omitted there).

ROM branches are rebased onto `lineage-24.0` when it moves. The local manifests select the
matching optional branch for each ROM (`lineage-24.0`, `seventeen` or `cnb`).

## Included features (generic `lineage-24.0`)

- **XiaomiParts** (`com.xiaomi.settings`): colour modes, adaptive refresh rate, touch settings,
  haptics calibration, eSIM, battery health, charging controls, display extras, thermal
  profile tile and pickup-to-wake.
- **Charging control and PowerShare**: Lineage Health LIMIT on
  `/sys/class/xm_power/charger/smart_charge/soc_limit` and Lineage PowerShare on
  `reverse_chg_mode`, with the device overlays and sysfs ownership/permissions.
- **Battery health page**: read-only state of health, cycle count, design capacity,
  manufacturing date and first-use date from `/sys/class/xm_power/fg_master/*`.
- **Charging page**: Night charging through the vendor MiCharge service. The Lineage Health
  charge limit stays in the system Battery settings instead of duplicating that shortcut here.
- **Edge rejection** levels (default, strong, wake) using the stock touch feature mode 15.
- **Display extras**: Reading mode with intensity and True Tone through the vendor
  `IDisplayFeature` service.
- **Glove mode** through touch feature mode 40.
- **Haptics calibration**: profiles, gain curves and per-effect tuning through the
  `IVibratorTuner` V2 service.

Unsupported/unsafe options are intentionally omitted: the stock `smart_chg` protection modes
(dependent on the missing PowerCenter provider and cloud policy), sunlight mode, and
water-camera touch mode. Night charging and the manual charge limit cover the safe charging
controls.

## Optional patches

Optional-specific changes to other source projects are carried as patches in this repository
and applied by `vendorsetup.sh`/`apply-patches.sh` at envsetup, only when this repository is
present. The clean device trees therefore carry no optional feature patches themselves.

- `patches/device/xiaomi/pudding/` — vibrator tuner and calibrated gain curves.
- `patches/device/xiaomi/sm8850-common/` — `IVibratorTuner` VINTF and SELinux declarations.
- The tuner AIDL module lives in `vibratortuner/aidl/` in this repository.

A patch project directory may contain a `.optional` marker; the patch is then skipped when
that project is absent (used by ROM-specific patches such as the PixelOS `vendor/custom`
overlay on the `seventeen` branch).

## PixelOS additions (`seventeen`)

- **Music recognition Quick Settings tile** for on-demand song recognition through
  `MusicRecognitionManager`/SoundSearch.
- **Now Playing (ambient music recognition)**: pre-grants Android System Intelligence the
  microphone and notification permissions, fetches the Pixel music-detector model into the
  product partition, and carries the sound-trigger music shim and the `vendor/custom` index
  manifest overlay patch in this repository's `patches/` (applied by `vendorsetup.sh`).
- **Now Playing model**: Android System Intelligence (`com.google.android.as`) greys out the
  Now Playing switch unless the Pixel music-detector files are present in
  `/product/etc/firmware`. They are Google proprietary firmware and are not stored in this
  repository. During product configuration `tools/fetch-nowplaying-model.sh` downloads the
  two files from TheMuppets `proprietary_vendor_google_barbet` at pinned commit
  `c17e31ec9950bfd3c54690047be31b03b45495cf`, checks their SHA-256 sums and keeps them in the
  build-local, untracked `vendor/xiaomi/pudding-nowplaying/` bundle.
- **Sound-trigger shim**: the Qualcomm sound-trigger HAL on this platform cannot execute
  Google's model, so `patches/frameworks/base/0001-soundtrigger-Add-music-trigger-shim-for-Now-Playing.patch`
  adds a middleware wrapper that intercepts the Google music UUIDs and generates the trigger
  ASI expects (`periodic` mode by default, with `acd` and `off` selectable through
  `persist.sys.pudding.nowplaying.mode`). Other sound models, including the assistant
  hotword, are passed through unchanged.
- **Song index manifest**: ASI needs `NowPlaying__ambient_music_index_manifest_17_09_02`
  (without it the settings page stays on "Downloading song database").
  `patches/vendor/custom/0001-overlay-Set-the-Now-Playing-song-index-manifest.patch` sets it
  to the same Pixel v3 index manifest URL used by stock Pixel overlays. The first enable
  downloads the index shards for the device country (about 220 MB for `de`) in the
  background. The flag points at a fixed dated manifest; update the patch when tracking a
  newer stock Pixel/LineageOS overlay value.

## Using it with a ROM tree

Add the project to the local manifest next to the device trees, using the branch for the ROM:

```xml
<project path="device/xiaomi/pudding-optional" name="device_xiaomi_pudding-optional"
         remote="pudding" revision="lineage-24.0" />
```

Use `revision="seventeen"` for PixelOS 17 and `revision="cnb"` for Neoteric-OS 5.0. The device
tree's `device.mk` includes the pack when it exists:

```makefile
$(call inherit-product-if-exists, device/xiaomi/pudding-optional/optional.mk)
```

Without the project in the manifest the clean device tree builds normally without these
features. The `lineage-24.0` and `seventeen` branches target LineageOS 24.0 / PixelOS 17
(which provide the Lineage Health and PowerShare HAL sources); the `cnb` branch omits those
two providers for Neoteric-OS 5.0.

## License

Apache-2.0, with the original copyright notices in each file (Paranoid Android and The
LineageOS Project).
