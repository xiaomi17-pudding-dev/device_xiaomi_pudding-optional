/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charging

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.ServiceManager
import android.util.Log

/**
 * Minimal raw-binder access to the vendor MiCharge AIDL service.
 *
 * The vendor interface uses a stable AIDL instance name and the stock framework wraps these calls
 * through miui.util.IMiCharge (getNightChargingState: transaction 19, setNightChargingState:
 * transaction 44 with a decimal string argument and an int status reply where 0 means success).
 */
object MiChargeWrapper {

    private const val TAG = "XiaomiPartsMiCharge"
    private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)

    private const val SERVICE_NAME = "vendor.xiaomi.hardware.micharge.IMiCharge/default"
    private const val DESCRIPTOR = "vendor.xiaomi.hardware.micharge.IMiCharge"
    private const val TRANSACTION_GET_NIGHT_CHARGING_STATE = 19
    private const val TRANSACTION_SET_NIGHT_CHARGING_STATE = 44

    fun isAvailable(): Boolean =
        runCatching { ServiceManager.getService(SERVICE_NAME) != null }.getOrDefault(false)

    fun getNightChargingState(): Boolean? {
        val binder = getService() ?: return null
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(DESCRIPTOR)
            if (!binder.transact(TRANSACTION_GET_NIGHT_CHARGING_STATE, data, reply, 0)) {
                Log.w(TAG, "getNightChargingState transaction failed")
                return null
            }
            reply.readException()
            when (val value = reply.readString()?.trim()) {
                "1",
                "true" -> true
                "0",
                "false" -> false
                else -> {
                    if (DEBUG) Log.w(TAG, "Unexpected night charging state: $value")
                    null
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "getNightChargingState failed", e)
            null
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    fun setNightChargingState(enabled: Boolean): Boolean {
        val binder = getService() ?: return false
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(DESCRIPTOR)
            data.writeString(if (enabled) "1" else "0")
            if (!binder.transact(TRANSACTION_SET_NIGHT_CHARGING_STATE, data, reply, 0)) {
                Log.w(TAG, "setNightChargingState transaction failed")
                return false
            }
            reply.readException()
            val status = reply.readInt()
            if (DEBUG) Log.d(TAG, "setNightChargingState($enabled) status=$status")
            status == 0
        } catch (e: Exception) {
            Log.e(TAG, "setNightChargingState failed", e)
            false
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    private fun getService(): IBinder? {
        val binder =
            runCatching { ServiceManager.getService(SERVICE_NAME) }.getOrNull() ?: return null
        return Binder.allowBlocking(binder)
    }
}
