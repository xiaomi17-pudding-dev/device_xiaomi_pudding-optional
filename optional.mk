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

# Neoteric-OS does not ship the Lineage Health/PowerShare provider sources;
# their optional charging limit and reverse wireless charging are omitted on
# this branch. Night charging and battery health stay available in XiaomiParts.

# SELinux policy for the optional Xiaomi sysfs nodes
BOARD_VENDOR_SEPOLICY_DIRS += \
    $(PUDDING_OPTIONAL_PATH)/sepolicy/vendor
