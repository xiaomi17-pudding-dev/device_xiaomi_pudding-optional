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

## Neoteric-OS adjustments (`cnb`)

Neoteric-OS does not ship the Lineage Health and Lineage PowerShare provider sources. This
branch omits the optional charge limit and reverse wireless charging configuration, their
SELinux rules and overlay resources. The XiaomiParts Night charging switch and battery health
page remain available.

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
