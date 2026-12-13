package com.cdulibangent.hotspotmanager

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cdulibangent.hotspotmanager.data.ClientPreferences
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
                HotspotManagerScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HotspotManagerScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    var isShizukuAlive by remember { mutableStateOf(ShizukuManager.isShizukuAvailable()) }
    var hasPermission by remember { mutableStateOf(ShizukuManager.hasPermission()) }
    var clients by remember { mutableStateOf<List<HotspotClient>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    
    var clientToRename by remember { mutableStateOf<HotspotClient?>(null) }
    
    // Danh sách các MAC đang bị chặn
    var blockedMacs by remember { mutableStateOf<Set<String>>(emptySet()) }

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hotspot Manager") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isShizukuAlive) {
                Text(text = "Shizuku chưa chạy ❌", color = MaterialTheme.colorScheme.error)
                Button(onClick = { isShizukuAlive = ShizukuManager.isShizukuAvailable() }) { Text("Kiểm tra lại") }
            } else if (!hasPermission) {
                Text(text = "Chưa cấp quyền Shizuku ⚠️", color = MaterialTheme.colorScheme.primary)
                Button(onClick = { ShizukuManager.requestPermission() }) { Text("Cấp quyền") }
            } else {
                Button(
                    onClick = {
                        isLoading = true
                        scope.launch {
                            clients = HotspotController.getConnectedClients(context)
                            isLoading = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isLoading) "Đang quét..." else "Lấy danh sách thiết bị")
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (clients.isEmpty() && !isLoading) {
                    Text(text = "Không có thiết bị nào kết nối.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(clients) { client ->
                            val isBlocked = blockedMacs.contains(client.macAddress)
                            
                            ClientCard(
                                client = client,
                                isBlocked = isBlocked,
                                onRenameClick = { clientToRename = client },
                                onToggleBlockClick = {
                                    scope.launch {
                                        if (isBlocked) {
                                            val success = HotspotController.unblockClient(client.macAddress)
                                            if (success) {
                                                blockedMacs = blockedMacs - client.macAddress
                                                Toast.makeText(context, "Đã bỏ chặn ${client.macAddress}", Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            val success = HotspotController.blockClient(client.macAddress)
                                            if (success) {
                                                blockedMacs = blockedMacs + client.macAddress
                                                Toast.makeText(context, "Đã Kick ${client.macAddress}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialog đổi tên (Giữ nguyên)
    if (clientToRename != null) {
        val prefs = ClientPreferences(context)
        var newName by remember { mutableStateOf(clientToRename!!.customName) }
        AlertDialog(
            onDismissRequest = { clientToRename = null },
            title = { Text("Đổi tên thiết bị") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Tên mới") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val mac = clientToRename!!.macAddress
                    prefs.saveName(mac, newName)
                    clients = clients.map { if (it.macAddress == mac) it.copy(customName = newName) else it }
                    clientToRename = null
                }) { Text("Lưu") }
            },
            dismissButton = { TextButton(onClick = { clientToRename = null }) { Text("Hủy") } }
        )
    }
}

@Composable
fun ClientCard(
    client: HotspotClient, 
    isBlocked: Boolean,
    onRenameClick: () -> Unit,
    onToggleBlockClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        // Nếu bị chặn, đổi màu nền sang màu đỏ nhạt để dễ nhận biết
        colors = CardDefaults.cardColors(
            containerColor = if (isBlocked) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tên: ${client.customName}", 
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isBlocked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(text = "IP: ${client.ipAddress}", style = MaterialTheme.typography.bodyMedium)
                Text(text = "MAC: ${client.macAddress}", style = MaterialTheme.typography.bodySmall)
            }
            
            // Nút sửa tên
            IconButton(onClick = onRenameClick) {
                Text("✏️", style = MaterialTheme.typography.titleLarge)
            }
            
            // Nút Kick / Unblock
            IconButton(onClick = onToggleBlockClick) {
                if (isBlocked) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = "Bỏ chặn", tint = MaterialTheme.colorScheme.primary)
                } else {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "Kick", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
