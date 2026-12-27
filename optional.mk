#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

# Optional feature pack for the Xiaomi 17 (pudding).
# This makefile is included by the device tree with inherit-product-if-exists, so builds
# without this repository are unchanged.

PUDDING_OPTIONAL_PATH := device/xiaomi/pudding-optional

PRODUCT_SOONG_NAMESPACES += \
    $(PUDDING_OPTIONAL_PATH)

PRODUCT_PACKAGES += \
    FrameworksResPuddingOptional \
    SettingsResPuddingOptional \
    XiaomiParts \
    XiaomiPartsResPudding \
    init.pudding.optional.rc

# Lineage Health: charge limit through the Xiaomi smart-charge node
$(call soong_config_set_bool,lineage_health,charging_control_supports_limit,true)
$(call soong_config_set_bool,lineage_health,charging_control_supports_toggle,false)
$(call soong_config_set_bool,lineage_health,charging_control_supports_bypass,false)
$(call soong_config_set_bool,lineage_health,charging_control_supports_deadline,false)
$(call soong_config_set,lineage_health,charging_control_limit_start_path,/sys/class/xm_power/charger/smart_charge/soc_limit)
$(call soong_config_set,lineage_health,charging_control_limit_stop_path,/sys/class/xm_power/charger/smart_charge/soc_limit)

# Lineage PowerShare: reverse wireless charging
$(call soong_config_set,lineage_powershare,powershare_path,/sys/class/xm_power/charger/wls_rev_charge/reverse_chg_mode)
$(call soong_config_set,lineage_powershare,powershare_enabled,1)
$(call soong_config_set,lineage_powershare,powershare_disabled,0)

PRODUCT_PACKAGES += \
    vendor.lineage.health-service.default \
    vendor.lineage.powershare-service.default

# SELinux policy for the optional sysfs nodes and Lineage Health/PowerShare HALs
BOARD_VENDOR_SEPOLICY_DIRS += \
    $(PUDDING_OPTIONAL_PATH)/sepolicy/vendor

# Now Playing (Pixel ambient music recognition): ASI only enables its switch when the Pixel
# music-detector model files are present. They are Google proprietary firmware, so they are
# fetched into a build-local ignored bundle by the pinned, hash-verified script below and are
# never part of this repository.
PUDDING_NOWPLAYING_MODEL_DIR ?= vendor/xiaomi/pudding-nowplaying/product/etc/firmware
ifeq ($(wildcard $(PUDDING_NOWPLAYING_MODEL_DIR)/music_detector.sound_model),)
$(shell $(PUDDING_OPTIONAL_PATH)/tools/fetch-nowplaying-model.sh >/dev/null 2>&1 || true)
endif
ifneq ($(wildcard $(PUDDING_NOWPLAYING_MODEL_DIR)/music_detector.sound_model)$(wildcard $(PUDDING_NOWPLAYING_MODEL_DIR)/music_detector.descriptor),)
PRODUCT_COPY_FILES += \
    $(PUDDING_NOWPLAYING_MODEL_DIR)/music_detector.sound_model:$(TARGET_COPY_OUT_PRODUCT)/etc/firmware/music_detector.sound_model \
    $(PUDDING_NOWPLAYING_MODEL_DIR)/music_detector.descriptor:$(TARGET_COPY_OUT_PRODUCT)/etc/firmware/music_detector.descriptor
endif

PRODUCT_COPY_FILES += \
    $(PUDDING_OPTIONAL_PATH)/default-permissions/pudding-nowplaying.xml:$(TARGET_COPY_OUT_PRODUCT)/etc/default-permissions/pudding-nowplaying.xml
