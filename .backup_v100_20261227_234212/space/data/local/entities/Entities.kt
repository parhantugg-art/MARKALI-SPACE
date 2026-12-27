package com.markali.space.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "applications")
data class ApplicationEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val isInstalled: Boolean,
    val profileTag: String,
    val category: String,
    val lastSyncedAt: Long,
    val notes: String = ""
)

@Entity(tableName = "environments")
data class EnvironmentEntity(
    @PrimaryKey val envId: String,
    val displayName: String,
    val mode: String,
    val status: String,
    val isAdminActive: Boolean,
    val isProfileOwner: Boolean,
    val updatedAt: Long,
    val notes: String = ""
)

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val envId: String,
    val profileName: String,
    val profileType: String,
    val isActive: Boolean,
    val createdAt: Long,
    val lastInspectedAt: Long = 0L
)

@Entity(tableName = "proxy_configurations")
data class ProxyConfigurationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val username: String,
    val encryptedPassword: String,
    val localPort: Int = 10808,
    val isSelected: Boolean = false,
    val lastLatencyMs: Long = -1L,
    val lastStatus: String = "Belum diuji",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vpn_configurations")
data class VpnConfigurationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val protocol: String,
    val serverHost: String,
    val serverPort: Int,
    val dnsServer: String,
    val tunnelAddress: String = "10.88.0.2",
    val encryptedConfig: String = "",
    val autoReconnect: Boolean = true,
    val isActive: Boolean = false,
    val lastStatus: String = "Siap",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val module: String,
    val action: String,
    val detail: String,
    val status: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val settingKey: String,
    val settingValue: String,
    val updatedAt: Long = System.currentTimeMillis()
)
