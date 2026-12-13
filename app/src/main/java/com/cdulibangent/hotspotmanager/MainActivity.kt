package com.cdulibangent.hotspotmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cdulibangent.hotspotmanager.data.model.HotspotClient
import com.cdulibangent.hotspotmanager.shizuku.HotspotController
import com.cdulibangent.hotspotmanager.shizuku.ShizukuManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    HotspotManagerScreen()
                }
            }
        }
    }
}

@Composable
fun HotspotManagerScreen() {
    val scope = rememberCoroutineScope()
    
    // Trạng thái Shizuku
    var isShizukuAlive by remember { mutableStateOf(ShizukuManager.isShizukuAvailable()) }
    var hasPermission by remember { mutableStateOf(ShizukuManager.hasPermission()) }

    // Trạng thái lấy danh sách
    var clients by remember { mutableStateOf<List<HotspotClient>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    val permissionListener = remember {
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == ShizukuManager.PERMISSION_REQUEST_CODE) {
                hasPermission = grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        }
    }

    DisposableEffect(Unit) {
        Shizuku.addRequestPermissionResultListener(permissionListener)
        isShizukuAlive = ShizukuManager.isShizukuAvailable()
        hasPermission = ShizukuManager.hasPermission()
        onDispose { Shizuku.removeRequestPermissionResultListener(permissionListener) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "Hotspot Manager", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))

        if (!isShizukuAlive) {
            Text(text = "Shizuku chưa chạy ❌", color = MaterialTheme.colorScheme.error)
            Button(onClick = { isShizukuAlive = ShizukuManager.isShizukuAvailable() }) {
                Text("Kiểm tra lại")
            }
        } else if (!hasPermission) {
            Text(text = "Chưa cấp quyền Shizuku ⚠️", color = MaterialTheme.colorScheme.primary)
            Button(onClick = { ShizukuManager.requestPermission() }) {
                Text("Cấp quyền")
            }
        } else {
            // KHU VỰC HOẠT ĐỘNG CHÍNH
            Button(
                onClick = {
                    isLoading = true
                    scope.launch {
                        clients = HotspotController.getConnectedClients()
                        isLoading = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isLoading) "Đang quét..." else "Lấy danh sách thiết bị")
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (clients.isEmpty() && !isLoading) {
                Text(text = "Không có thiết bị nào kết nối (hoặc bấm nút để quét).")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(clients) { client ->
                        ClientCard(client)
                    }
                }
            }
        }
    }
}

@Composable
fun ClientCard(client: HotspotClient) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = "Tên: ${client.customName}", style = MaterialTheme.typography.titleMedium)
            Text(text = "IP: ${client.ipAddress}", style = MaterialTheme.typography.bodyMedium)
            Text(text = "MAC: ${client.macAddress}", style = MaterialTheme.typography.bodySmall)
        }
    }
}
