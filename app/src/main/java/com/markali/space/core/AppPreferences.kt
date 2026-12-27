package com.markali.space.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.markaliDataStore by preferencesDataStore(name = "markali_space_prefs")

class AppPreferences(private val context: Context) {
    private val keyAutoReconnect = booleanPreferencesKey("vpn_auto_reconnect")
    private val keyLastTab = stringPreferencesKey("last_tab")
    private val keyShowSystemApps = booleanPreferencesKey("show_system_apps")
    private val keyDefaultDns = stringPreferencesKey("default_dns")

    val autoReconnect: Flow<Boolean> = context.markaliDataStore.data.map { it[keyAutoReconnect] ?: true }
    val showSystemApps: Flow<Boolean> = context.markaliDataStore.data.map { it[keyShowSystemApps] ?: false }
    val defaultDns: Flow<String> = context.markaliDataStore.data.map { it[keyDefaultDns] ?: "1.1.1.1" }
    val lastTab: Flow<String> = context.markaliDataStore.data.map { it[keyLastTab] ?: "home" }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.markaliDataStore.edit { it[keyAutoReconnect] = enabled }
    }

    suspend fun setShowSystemApps(enabled: Boolean) {
        context.markaliDataStore.edit { it[keyShowSystemApps] = enabled }
    }

    suspend fun setDefaultDns(dns: String) {
        context.markaliDataStore.edit { it[keyDefaultDns] = dns.trim() }
    }

    suspend fun setLastTab(route: String) {
        context.markaliDataStore.edit { it[keyLastTab] = route }
    }
}
