package com.cdulibangent.hotspotmanager.shizuku

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

object ShizukuManager {
    const val PERMISSION_REQUEST_CODE = 1001

    // Kiểm tra xem dịch vụ Shizuku đã chạy trên máy chưa
    fun isShizukuAvailable(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (e: Exception) {
            false
        }
    }

    // Kiểm tra xem app của chúng ta đã được cấp quyền Shizuku chưa
    fun hasPermission(): Boolean {
        if (!isShizukuAvailable()) return false
        return try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    // Yêu cầu cấp quyền Shizuku
    fun requestPermission() {
        if (isShizukuAvailable() && !hasPermission()) {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        }
    }
}
