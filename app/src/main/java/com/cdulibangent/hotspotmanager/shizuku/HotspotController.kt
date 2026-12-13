package com.cdulibangent.hotspotmanager.shizuku

import com.cdulibangent.hotspotmanager.data.model.HotspotClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.ShizukuRemoteProcess
import java.lang.reflect.Method

object HotspotController {

    // Biến cache để lưu phương thức newProcess sau khi tìm thấy, tránh phải tìm lại nhiều lần
    private var newProcessMethod: Method? = null

    /**
     * Hàm hỗ trợ thực thi lệnh shell thông qua Shizuku bằng Reflection.
     * Cần thiết vì Shizuku 13+ đã ẩn hàm newProcess.
     */
    private fun createShizukuProcess(command: String): ShizukuRemoteProcess? {
        return try {
            // Nếu chưa tìm thấy phương thức, tìm và lưu lại
            if (newProcessMethod == null) {
                val shizukuClass = Class.forName("rikka.shizuku.Shizuku")
                // Tìm hàm newProcess với các tham số tương ứng
                val method = shizukuClass.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                )
                method.isAccessible = true // Ép buộc truy cập vào hàm private
                newProcessMethod = method
            }

            // Gọi hàm và ép kiểu kết quả trả về
            val process = newProcessMethod?.invoke(
                null,
                arrayOf("sh", "-c", command), // Lệnh cần chạy
                null, // Thư mục làm việc (null = mặc định)
                null  // Biến môi trường (null = mặc định)
            ) as? ShizukuRemoteProcess
            
            process
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Hàm lấy danh sách thiết bị đang kết nối
    suspend fun getConnectedClients(): List<HotspotClient> = withContext(Dispatchers.IO) {
        if (!ShizukuManager.hasPermission()) return@withContext emptyList()

        val clients = mutableListOf<HotspotClient>()
        try {
            // Sử dụng hàm reflection vừa tạo để chạy lệnh "ip neigh"
            val process = createShizukuProcess("ip neigh show")

            if (process != null) {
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
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext clients
    }
}
