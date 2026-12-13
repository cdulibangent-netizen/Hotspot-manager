package com.cdulibangent.hotspotmanager.data.model

data class HotspotClient(
    val ipAddress: String,
    val macAddress: String,
    val customName: String = "Thiết bị lạ"
)
