package com.markali.space.domain

import com.markali.space.data.local.entities.ApplicationEntity
import com.markali.space.data.local.entities.EnvironmentEntity
import com.markali.space.data.local.entities.ProfileEntity
import com.markali.space.data.local.entities.ProxyConfigurationEntity
import com.markali.space.data.local.entities.SessionEntity
import com.markali.space.data.local.entities.SettingsEntity
import com.markali.space.data.local.entities.VpnConfigurationEntity
import kotlinx.coroutines.flow.Flow

interface MarkaliRepository {
    val applications: Flow<List<ApplicationEntity>>
    val environments: Flow<List<EnvironmentEntity>>
    val profiles: Flow<List<ProfileEntity>>
    val proxies: Flow<List<ProxyConfigurationEntity>>
    val vpnConfigs: Flow<List<VpnConfigurationEntity>>
    val sessions: Flow<List<SessionEntity>>
    val settings: Flow<List<SettingsEntity>>

    suspend fun syncApplications(apps: List<InstalledAppInfo>)
    suspend fun markAppUninstalled(packageName: String)
    suspend fun saveEnvironment(env: EnvironmentEntity)
    suspend fun deleteEnvironment(envId: String)
    suspend fun createProfile(envId: String, name: String, type: String): Long
    suspend fun markProfileInspected(profile: ProfileEntity)
    suspend fun setActiveProfile(id: Long)
    suspend fun deleteProfile(id: Long)
    suspend fun saveProxy(
        id: Long,
        name: String,
        protocol: String,
        host: String,
        port: Int,
        username: String,
        plainPassword: String,
        localPort: Int
    ): Long
    suspend fun deleteProxy(entity: ProxyConfigurationEntity)
    suspend fun selectProxy(id: Long)
    suspend fun updateProxyTest(id: Long, latencyMs: Long, status: String)
    fun decryptSecret(cipherText: String): String

    suspend fun saveVpnConfig(
        id: Long,
        name: String,
        protocol: String,
        serverHost: String,
        serverPort: Int,
        dnsServer: String,
        tunnelAddress: String,
        rawConfig: String,
        autoReconnect: Boolean
    ): Long
    suspend fun deleteVpnConfig(entity: VpnConfigurationEntity)
    suspend fun setActiveVpnConfig(id: Long)
    suspend fun updateVpnStatus(id: Long, status: String)

    suspend fun logSession(module: String, action: String, detail: String, status: String)
    suspend fun clearSessions()
    suspend fun upsertSetting(key: String, value: String)
}
