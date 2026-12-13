package com.cdulibangent.hotspotmanager.shizuku

import com.cdulibangent.hotspotmanager.data.model.HotspotClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

object HotspotController {

    // Hàm lấy danh sách thiết bị đang kết nối
    suspend fun getConnectedClients(): List<HotspotClient> = withContext(Dispatchers.IO) {
        if (!ShizukuManager.hasPermission()) return@withContext emptyList()

        val clients = mutableListOf<HotspotClient>()
        try {
            // Chạy lệnh "ip neigh" để xem bảng ARP (thiết bị nào đang kết nối wifi/hotspot)
            // Lệnh này cần quyền shell (Shizuku cung cấp)
            val process = Shizuku.newProcess(arrayOf("sh", "-c", "ip neigh show"), null, null)
            val reader = process.inputStream.bufferedReader()
            var line: String? = reader.readLine()
            
            while (line != null) {
                // Output thường có dạng: 192.168.43.100 dev wlan0 lladdr AA:BB:CC:DD:EE:FF REACHABLE
                val parts = line.trim().split("\\s+".toRegex())
                if (parts.size >= 5 && parts.contains("lladdr")) {
                    val ip = parts[0]
                    val macIndex = parts.indexOf("lladdr") + 1
                    val mac = if (macIndex < parts.size) parts[macIndex] else "Unknown"
                    
                    // Lọc bỏ địa chỉ IP của chính máy phát (thường là .1)
                    if (!ip.endsWith(".1") && mac != "00:00:00:00:00:00") {
                        clients.add(HotspotClient(ipAddress = ip, macAddress = mac))
                    }
                }
                line = reader.readLine()
            }
            process.waitFor()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext clients
    }
}
