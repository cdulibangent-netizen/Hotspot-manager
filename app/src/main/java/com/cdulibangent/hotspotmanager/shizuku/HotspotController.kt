package com.cdulibangent.hotspotmanager.shizuku

import android.content.Context
import com.cdulibangent.hotspotmanager.data.ClientPreferences
import com.cdulibangent.hotspotmanager.data.model.HotspotClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.ShizukuRemoteProcess
import java.lang.reflect.Method

object HotspotController {

    private var newProcessMethod: Method? = null

    private fun createShizukuProcess(command: String): ShizukuRemoteProcess? {
        return try {
            if (newProcessMethod == null) {
                val shizukuClass = Class.forName("rikka.shizuku.Shizuku")
                val method = shizukuClass.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                )
                method.isAccessible = true
                newProcessMethod = method
            }
            val process = newProcessMethod?.invoke(null, arrayOf("sh", "-c", command), null, null) as? ShizukuRemoteProcess
            process
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun getConnectedClients(context: Context): List<HotspotClient> = withContext(Dispatchers.IO) {
        if (!ShizukuManager.hasPermission()) return@withContext emptyList()

        val prefs = ClientPreferences(context)
        val clients = mutableListOf<HotspotClient>()
        
        try {
            val process = createShizukuProcess("ip neigh show")

            if (process != null) {
                val reader = process.inputStream.bufferedReader()
                var line: String? = reader.readLine()

                while (line != null) {
                    val parts = line.trim().split("\\s+".toRegex())
                    if (parts.size >= 5 && parts.contains("lladdr")) {
                        val ip = parts[0]
                        val macIndex = parts.indexOf("lladdr") + 1
                        val mac = if (macIndex < parts.size) parts[macIndex] else "Unknown"

                        if (!ip.endsWith(".1") && mac != "00:00:00:00:00:00") {
                            val savedName = prefs.getName(mac) ?: "Thiết bị lạ"
                            clients.add(HotspotClient(ipAddress = ip, macAddress = mac, customName = savedName))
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

    // Tính năng Kick: Chặn MAC bằng iptables
    suspend fun blockClient(macAddress: String): Boolean = withContext(Dispatchers.IO) {
        if (!ShizukuManager.hasPermission()) return@withContext false
        try {
            // Chèn luật DROP vào bảng FORWARD
            val process = createShizukuProcess("iptables -I FORWARD -m mac --mac-source $macAddress -j DROP")
            val result = process?.waitFor() == 0
            process?.destroy()
            result
        } catch (e: Exception) {
            false
        }
    }

    // Tính năng Unblock: Bỏ chặn MAC
    suspend fun unblockClient(macAddress: String): Boolean = withContext(Dispatchers.IO) {
        if (!ShizukuManager.hasPermission()) return@withContext false
        try {
            // Xóa luật DROP khỏi bảng FORWARD
            val process = createShizukuProcess("iptables -D FORWARD -m mac --mac-source $macAddress -j DROP")
            val result = process?.waitFor() == 0
            process?.destroy()
            result
        } catch (e: Exception) {
            false
        }
    }
}
