# Xiaomi 17 (pudding) optional features

Optional feature pack for the Xiaomi 17 (`pudding`) on Android 17 (LineageOS 24.0 / PixelOS 17).
It contains the XiaomiParts control app and the optional system integration for charging,
display and touch features. The stock firmware baseline is HyperOS **OS4.0.4.0.XPCEUXM**.

This repository is intentionally separate from the device trees: the device tree includes it
with `inherit-product-if-exists`, so a build without this repository stays unchanged, while
syncing it enables the feature pack. `lineage.xml` in `local_manifests_pudding` includes the
project; remove that entry (or leave the directory out of the source tree) for a clean build
without the pack.

## Included features

- **XiaomiParts** (`com.xiaomi.settings`): colour modes, adaptive refresh rate, touch settings,
  haptics calibration, eSIM, battery health, charging controls, display extras, music
  recognition, thermal profile tile and pickup-to-wake.
- **Charging control and PowerShare**: Lineage Health LIMIT on
  `/sys/class/xm_power/charger/smart_charge/soc_limit` and Lineage PowerShare on
  `reverse_chg_mode`, with the device overlays and sysfs ownership/permissions.
- **Battery health page**: read-only state of health, cycle count, design capacity,
  manufacturing date and first-use date from `/sys/class/xm_power/fg_master/*`.
- **Charging page**: Night charging through the vendor MiCharge service and a shortcut to the
  system Battery page for the lineage health charge limit.
- **Music recognition Quick Settings tile** for on-demand song recognition.
- **Edge rejection** levels (default, strong, wake) using the stock touch feature mode 15.
- **Display extras**: Reading mode with intensity and True Tone through the vendor
  `IDisplayFeature` service.
- **Glove mode** through touch feature mode 40.

Unsupported/unsafe options are intentionally omitted: the stock `smart_chg` protection modes
(dependent on the missing PowerCenter provider and cloud policy), sunlight mode, and
water-camera touch mode. Night charging and the manual charge limit cover the safe charging
controls.

## Using it with a ROM tree

Add the project to the local manifest next to the device trees:

```xml
<project path="device/xiaomi/pudding-optional" name="device_xiaomi_pudding-optional"
         remote="pudding" revision="lineage-24.0" />
```

The device tree's `device.mk` includes the pack when it exists:

```makefile
$(call inherit-product-if-exists, device/xiaomi/pudding-optional/optional.mk)
```

Without the project in the manifest the clean device tree builds normally without these
features. The pack targets LineageOS 24.0 and PixelOS 17 (which provide the Lineage Health and
PowerShare HAL sources).

## License

Apache-2.0, with the original copyright notices in each file (Paranoid Android and The
LineageOS Project).
