#!/bin/bash
#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

# Sourced by build/envsetup.sh: apply the optional feature patches if their projects exist.
bash "$(gettop)/device/xiaomi/pudding-optional/apply-patches.sh"
echo "------------------------------------------------------------"
