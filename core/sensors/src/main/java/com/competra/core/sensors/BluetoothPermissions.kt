package com.competra.core.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Разрешения Bluetooth во время работы. Android 12+ — `BLUETOOTH_SCAN` (с `neverForLocation`) и
 * `BLUETOOTH_CONNECT`; Android 8–11 — `BLUETOOTH`/`BLUETOOTH_ADMIN` из манифеста, а для поиска нужна
 * геолокация (её приложение уже запрашивает).
 */
object BluetoothPermissions {

    /** Разрешения, которые нужно запросить для поиска и подключения датчика. */
    fun required(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    /** Есть всё для поиска датчиков. */
    fun canScan(context: Context): Boolean = required().all { granted(context, it) }

    /** Есть всё для подключения к сохранённому датчику (на Android 8–11 отдельного разрешения не нужно). */
    fun canConnect(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || granted(context, Manifest.permission.BLUETOOTH_CONNECT)

    private fun granted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
