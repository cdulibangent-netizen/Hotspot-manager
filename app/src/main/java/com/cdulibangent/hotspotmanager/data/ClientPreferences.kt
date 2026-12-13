package com.cdulibangent.hotspotmanager.data

import android.content.Context

class ClientPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("client_names_prefs", Context.MODE_PRIVATE)

    fun saveName(macAddress: String, name: String) {
        prefs.edit().putString(macAddress, name).apply()
    }

    fun getName(macAddress: String): String? {
        return prefs.getString(macAddress, null)
    }
}
