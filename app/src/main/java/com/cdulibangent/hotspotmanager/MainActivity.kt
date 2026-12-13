package com.cdulibangent.hotspotmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cdulibangent.hotspotmanager.shizuku.ShizukuManager
import dagger.hilt.android.AndroidEntryPoint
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
                    ShizukuScreen()
                }
            }
        }
    }
}

@Composable
fun ShizukuScreen() {
    val context = LocalContext.current
    
    // Các trạng thái của Shizuku
    var isShizukuAlive by remember { mutableStateOf(ShizukuManager.isShizukuAvailable()) }
    var hasPermission by remember { mutableStateOf(ShizukuManager.hasPermission()) }

    // Lắng nghe sự kiện cấp quyền
    val permissionListener = remember {
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == ShizukuManager.PERMISSION_REQUEST_CODE) {
                hasPermission = grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        }
    }

    // Đăng ký lắng nghe khi màn hình mở lên và hủy khi đóng
    DisposableEffect(Unit) {
        Shizuku.addRequestPermissionResultListener(permissionListener)
        // Cập nhật lại trạng thái mỗi khi UI render
        isShizukuAlive = ShizukuManager.isShizukuAvailable()
        hasPermission = ShizukuManager.hasPermission()
        
        onDispose {
            Shizuku.removeRequestPermissionResultListener(permissionListener)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "Chào mừng đến với Hotspot Manager!", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(32.dp))

        // Hiển thị trạng thái
        if (!isShizukuAlive) {
            Text(
                text = "Trạng thái: Shizuku chưa chạy ❌\nVui lòng mở app Shizuku và khởi động nó.",
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { 
                // Bấm vào đây để kiểm tra lại xem người dùng đã bật Shizuku chưa
                isShizukuAlive = ShizukuManager.isShizukuAvailable()
                hasPermission = ShizukuManager.hasPermission()
            }) {
                Text("Kiểm tra lại")
            }
        } else if (!hasPermission) {
            Text(
                text = "Trạng thái: Đã kết nối Shizuku ⚠️\nNhưng chưa được cấp quyền.",
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { ShizukuManager.requestPermission() }) {
                Text("Cấp quyền Shizuku")
            }
        } else {
            Text(
                text = "Trạng thái: Sẵn sàng hoạt động ✅",
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = "Tính năng quản lý Hotspot sẽ sớm xuất hiện ở đây!")
        }
    }
}
