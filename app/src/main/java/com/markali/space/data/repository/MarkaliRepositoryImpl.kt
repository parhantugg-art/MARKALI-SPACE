package com.markali.space.data.repository

import com.markali.space.core.CryptoManager
import com.markali.space.data.local.MarkaliDatabase
import com.markali.space.data.local.entities.ApplicationEntity
import com.markali.space.data.local.entities.EnvironmentEntity
import com.markali.space.data.local.entities.ProfileEntity
import com.markali.space.data.local.entities.ProxyConfigurationEntity
import com.markali.space.data.local.entities.SessionEntity
import com.markali.space.data.local.entities.SettingsEntity
import com.markali.space.data.local.entities.VpnConfigurationEntity
import com.markali.space.domain.InstalledAppInfo
import com.markali.space.domain.MarkaliRepository
import kotlinx.coroutines.flow.Flow

class MarkaliRepositoryImpl(
    private val db: MarkaliDatabase,
    private val crypto: CryptoManager
) : MarkaliRepository {
    override val applications: Flow<List<ApplicationEntity>> = db.applicationDao().observeAll()
    override val environments: Flow<List<EnvironmentEntity>> = db.environmentDao().observeAll()
    override val profiles: Flow<List<ProfileEntity>> = db.profileDao().observeAll()
    override val proxies: Flow<List<ProxyConfigurationEntity>> = db.proxyDao().observeAll()
    override val vpnConfigs: Flow<List<VpnConfigurationEntity>> = db.vpnDao().observeAll()
    override val sessions: Flow<List<SessionEntity>> = db.sessionDao().observeRecent()
    override val settings: Flow<List<SettingsEntity>> = db.settingsDao().observeAll()

    override suspend fun syncApplications(apps: List<InstalledAppInfo>) {
        val entities = apps.map {
            ApplicationEntity(
                packageName = it.packageName,
                label = it.label,
                versionName = it.versionName,
                versionCode = it.versionCode,
                isSystemApp = it.isSystemApp,
                isInstalled = it.isInstalled,
                profileTag = it.profileTag,
                category = it.category,
                lastSyncedAt = it.lastSyncedAt
            )
        }
        db.applicationDao().upsertAll(entities)
    }

    override suspend fun markAppUninstalled(packageName: String) {
        db.applicationDao().markUninstalled(packageName)
    }

    override suspend fun saveEnvironment(env: EnvironmentEntity) {
        db.environmentDao().upsert(env)
    }

    override suspend fun deleteEnvironment(envId: String) {
        db.environmentDao().deleteById(envId)
    }

    override suspend fun createProfile(envId: String, name: String, type: String): Long {
        return db.profileDao().insert(
            ProfileEntity(
                envId = envId,
                profileName = name.trim(),
                profileType = type,
                isActive = false,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun markProfileInspected(profile: ProfileEntity) {
        db.profileDao().update(profile.copy(lastInspectedAt = System.currentTimeMillis()))
    }

    override suspend fun setActiveProfile(id: Long) {
        db.profileDao().setActive(id)
    }

    override suspend fun deleteProfile(id: Long) {
        db.profileDao().deleteById(id)
    }

    override suspend fun saveProxy(
        id: Long,
        name: String,
        protocol: String,
        host: String,
        port: Int,
        username: String,
        plainPassword: String,
        localPort: Int
    ): Long {
        val existing = if (id > 0) db.proxyDao().getById(id) else null
        val encPass = when {
            plainPassword.isNotEmpty() -> crypto.encrypt(plainPassword)
            existing != null -> existing.encryptedPassword
            else -> ""
        }
        val entity = ProxyConfigurationEntity(
            id = id,
            name = name.trim(),
            protocol = protocol.uppercase(),
            host = host.trim(),
            port = port,
            username = username.trim(),
            encryptedPassword = encPass,
            localPort = localPort,
            isSelected = existing?.isSelected ?: false,
            lastLatencyMs = existing?.lastLatencyMs ?: -1L,
            lastStatus = existing?.lastStatus ?: "Belum diuji",
            updatedAt = System.currentTimeMillis()
        )
        return db.proxyDao().upsert(entity)
    }

    override suspend fun deleteProxy(entity: ProxyConfigurationEntity) {
        db.proxyDao().delete(entity)
    }

    override suspend fun selectProxy(id: Long) {
        db.proxyDao().select(id)
    }

    override suspend fun updateProxyTest(id: Long, latencyMs: Long, status: String) {
        db.proxyDao().updateTestResult(id, latencyMs, status, System.currentTimeMillis())
    }

    override fun decryptSecret(cipherText: String): String = crypto.decrypt(cipherText)

    override suspend fun saveVpnConfig(
        id: Long,
        name: String,
        protocol: String,
        serverHost: String,
        serverPort: Int,
        dnsServer: String,
        tunnelAddress: String,
        rawConfig: String,
        autoReconnect: Boolean
    ): Long {
        val existing = if (id > 0) db.vpnDao().getById(id) else null
        val encCfg = when {
            rawConfig.isNotBlank() -> crypto.encrypt(rawConfig)
            existing != null -> existing.encryptedConfig
            else -> ""
        }
        return db.vpnDao().upsert(
            VpnConfigurationEntity(
                id = id,
                name = name.trim(),
                protocol = protocol,
                serverHost = serverHost.trim(),
                serverPort = serverPort,
                dnsServer = dnsServer.trim(),
                tunnelAddress = tunnelAddress.trim().ifEmpty { "10.88.0.2" },
                encryptedConfig = encCfg,
                autoReconnect = autoReconnect,
                isActive = existing?.isActive ?: false,
                lastStatus = existing?.lastStatus ?: "Siap",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteVpnConfig(entity: VpnConfigurationEntity) {
        db.vpnDao().delete(entity)
    }

    override suspend fun setActiveVpnConfig(id: Long) {
        db.vpnDao().setActive(id)
    }

    override suspend fun updateVpnStatus(id: Long, status: String) {
        db.vpnDao().updateStatus(id, status, System.currentTimeMillis())
    }

    override suspend fun logSession(module: String, action: String, detail: String, status: String) {
        db.sessionDao().insert(SessionEntity(module = module, action = action, detail = detail, status = status))
    }

    override suspend fun clearSessions() {
        db.sessionDao().clearAll()
    }

    override suspend fun upsertSetting(key: String, value: String) {
        db.settingsDao().upsert(SettingsEntity(settingKey = key, settingValue = value))
    }
}
