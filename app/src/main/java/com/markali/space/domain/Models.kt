package com.markali.space.domain

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val isInstalled: Boolean,
    val profileTag: String = "PERSONAL",
    val category: String = "APP",
    val lastSyncedAt: Long = System.currentTimeMillis()
)

data class WhatsAppStatus(
    val packageName: String,
    val displayName: String,
    val installedInCurrentProfile: Boolean,
    val versionName: String,
    val availableInOtherProfiles: List<String>,
    val officialStoreUrl: String,
    val officialWebUrl: String
)

data class DeviceInfoSnapshot(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val availableStorageBytes: Long,
    val totalStorageBytes: Long,
    val availableRamBytes: Long,
    val totalRamBytes: Long,
    val lowMemory: Boolean,
    val appVersionName: String,
    val appVersionCode: Int,
    val environmentSummary: String
)

data class UserProfileInfo(
    val serialNumber: Long,
    val label: String,
    val isCurrentProfile: Boolean,
    val isQuietMode: Boolean,
    val isRunning: Boolean,
    val appCount: Int,
    val hasWhatsApp: Boolean,
    val hasWhatsAppBusiness: Boolean,
    val isSecondaryManagedByDo: Boolean = false
)

data class ProfileAppEntry(
    val userSerial: Long,
    val userLabel: String,
    val label: String,
    val packageName: String,
    val activityClassName: String,
    val isCurrentProfile: Boolean
)

data class AdbUserCommandPlan(
    val safeName: String,
    val mode: String,
    val installToolsCmd: String,
    val pairConnectCmd: String,
    val checkCapacityCmd: String,
    val mainActionCmd: String,
    val manageCmd: String,
    val fullScript: String,
    val note: String
)

data class EnvironmentSnapshot(
    val isManagedProfileOwner: Boolean,
    val isDeviceOwner: Boolean,
    val isAdminActive: Boolean,
    val profileCount: Int,
    val activeProfileTag: String,
    val workProfileSupported: Boolean,
    val canCreateManagedProfile: Boolean,
    val sdkCompatibilityNote: String,
    val managedPackages: List<String>,
    val statusText: String,
    val supportsMultipleUsers: Boolean = false,
    val hasOtherExistingProfile: Boolean = false,
    val profiles: List<UserProfileInfo> = emptyList(),
    val secondaryUsersCount: Int = 0
)

data class VpnRuntimeState(
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val reconnecting: Boolean = false,
    val activeProfileName: String = "",
    val serverHost: String = "",
    val serverPort: Int = 0,
    val dnsServer: String = "1.1.1.1",
    val protocol: String = "DNS_TUNNEL",
    val connectedAtMs: Long = 0L,
    val durationSec: Long = 0L,
    val dnsQueriesForwarded: Long = 0L,
    val diagnosticsNote: String = "Siap digunakan",
    val lastError: String? = null
)

data class ProxyRuntimeState(
    val running: Boolean = false,
    val profileName: String = "",
    val protocol: String = "HTTP",
    val localBindAddress: String = "127.0.0.1",
    val localPort: Int = 0,
    val upstreamHost: String = "",
    val upstreamPort: Int = 0,
    val activeConnections: Int = 0,
    val lastLatencyMs: Long = -1L,
    val lastError: String? = null
)

data class ProxyTestResult(
    val ok: Boolean,
    val latencyMs: Long,
    val message: String
)

data class DiagnosticsResult(
    val hostReachable: Boolean,
    val dnsReachable: Boolean,
    val latencyMs: Long,
    val summary: String
)

data class ParsedVpnConfig(
    val name: String,
    val protocol: String,
    val serverHost: String,
    val serverPort: Int,
    val dnsServer: String,
    val tunnelAddress: String,
    val rawConfig: String,
    val isNativeTunnelSupported: Boolean,
    val note: String
)
