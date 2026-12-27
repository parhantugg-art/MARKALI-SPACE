package com.markali.space.presentation

import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.markali.space.application.PackageLifecycleMonitor
import com.markali.space.core.AppContainer
import com.markali.space.core.Formatters
import com.markali.space.data.local.entities.ApplicationEntity
import com.markali.space.data.local.entities.EnvironmentEntity
import com.markali.space.data.local.entities.ProfileEntity
import com.markali.space.data.local.entities.ProxyConfigurationEntity
import com.markali.space.data.local.entities.SessionEntity
import com.markali.space.data.local.entities.SettingsEntity
import com.markali.space.data.local.entities.VpnConfigurationEntity
import com.markali.space.domain.DeviceInfoSnapshot
import com.markali.space.domain.EnvironmentSnapshot
import com.markali.space.domain.ProfileAppEntry
import com.markali.space.domain.ProxyRuntimeState
import com.markali.space.domain.VpnRuntimeState
import com.markali.space.domain.WhatsAppStatus
import com.markali.space.presentation.navigation.Destination
import com.markali.space.proxy.LocalProxyRelayService
import com.markali.space.proxy.ProxyStateHolder
import com.markali.space.proxy.ProxyTester
import com.markali.space.vpn.MarkaliVpnService
import com.markali.space.vpn.VpnConfigParser
import com.markali.space.vpn.VpnDiagnostics
import com.markali.space.vpn.VpnStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val appMgr = container.applicationManager
    private val waMgr = container.whatsAppManager
    private val envMgr = container.environmentManager
    private val deviceProvider = container.deviceInfoProvider
    private val prefs = container.preferences

    val apps: StateFlow<List<ApplicationEntity>> = repo.applications.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val environments: StateFlow<List<EnvironmentEntity>> = repo.environments.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val profiles: StateFlow<List<ProfileEntity>> = repo.profiles.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val proxies: StateFlow<List<ProxyConfigurationEntity>> = repo.proxies.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val vpnConfigs: StateFlow<List<VpnConfigurationEntity>> = repo.vpnConfigs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sessions: StateFlow<List<SessionEntity>> = repo.sessions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val settingsRows: StateFlow<List<SettingsEntity>> = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val autoReconnect: StateFlow<Boolean> = prefs.autoReconnect.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val showSystemApps: StateFlow<Boolean> = prefs.showSystemApps.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val defaultDns: StateFlow<String> = prefs.defaultDns.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "1.1.1.1")

    val vpnState: StateFlow<VpnRuntimeState> = VpnStateHolder.state
    val proxyState: StateFlow<ProxyRuntimeState> = ProxyStateHolder.state

    private val _selectedTab = MutableStateFlow(Destination.HOME)
    val selectedTab: StateFlow<Destination> = _selectedTab.asStateFlow()

    private val _appsSubTab = MutableStateFlow(0) // 0=All Apps, 1=WhatsApp
    val appsSubTab: StateFlow<Int> = _appsSubTab.asStateFlow()

    private val _networkSubTab = MutableStateFlow(0) // 0=VPN, 1=Proxy
    val networkSubTab: StateFlow<Int> = _networkSubTab.asStateFlow()

    private val _whatsAppStatuses = MutableStateFlow<List<WhatsAppStatus>>(emptyList())
    val whatsAppStatuses: StateFlow<List<WhatsAppStatus>> = _whatsAppStatuses.asStateFlow()

    private val _environment = MutableStateFlow(envMgr.inspect())
    val environment: StateFlow<EnvironmentSnapshot> = _environment.asStateFlow()

    private val _profileApps = MutableStateFlow<List<String>>(emptyList())
    val profileApps: StateFlow<List<String>> = _profileApps.asStateFlow()

    private val _profileAppEntries = MutableStateFlow<List<ProfileAppEntry>>(emptyList())
    val profileAppEntries: StateFlow<List<ProfileAppEntry>> = _profileAppEntries.asStateFlow()

    private val _deviceInfo = MutableStateFlow(deviceProvider.read("Memuat..."))
    val deviceInfo: StateFlow<DeviceInfoSnapshot> = _deviceInfo.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _diagnosticsText = MutableStateFlow("Belum ada diagnostik dijalankan.")
    val diagnosticsText: StateFlow<String> = _diagnosticsText.asStateFlow()

    private val lifecycleMonitor = PackageLifecycleMonitor(container.appContext) { action, pkg ->
        viewModelScope.launch(Dispatchers.IO) {
            val shortAct = action.substringAfterLast('.')
            if (action == Intent.ACTION_PACKAGE_REMOVED) repo.markAppUninstalled(pkg)
            repo.logSession("APPS", shortAct, pkg, "INFO")
            refreshAppsAndWhatsApp()
        }
    }

    init {
        lifecycleMonitor.start()
        refreshAll()
    }

    override fun onCleared() {
        lifecycleMonitor.stop()
        super.onCleared()
    }

    fun navigate(dest: Destination, appsSub: Int? = null, networkSub: Int? = null) {
        _selectedTab.value = dest
        if (appsSub != null) _appsSubTab.value = appsSub
        if (networkSub != null) _networkSubTab.value = networkSub
        viewModelScope.launch { prefs.setLastTab(dest.route) }
    }

    fun setAppsSubTab(index: Int) { _appsSubTab.value = index }
    fun setNetworkSubTab(index: Int) { _networkSubTab.value = index }
    fun clearBanner() { _bannerMessage.value = null }

    fun notifyMessage(msg: String) {
        _bannerMessage.value = msg
    }

    fun refreshAll() {
        viewModelScope.launch(Dispatchers.IO) {
            val env = envMgr.inspect()
            val entries = envMgr.listProfileAppEntries()
            _environment.value = env
            _deviceInfo.value = deviceProvider.read(env.statusText)
            _profileAppEntries.value = entries
            _profileApps.value = entries.map { "${it.userLabel}: ${it.label} (${it.packageName})" }
            repo.saveEnvironment(
                EnvironmentEntity(
                    envId = "primary",
                    displayName = "MARKALI SPACE Primary",
                    mode = env.activeProfileTag,
                    status = env.statusText,
                    isAdminActive = env.isAdminActive,
                    isProfileOwner = env.isManagedProfileOwner || env.isDeviceOwner,
                    updatedAt = System.currentTimeMillis(),
                    notes = env.sdkCompatibilityNote
                )
            )
            refreshAppsAndWhatsApp()
        }
    }

    fun refreshAppsAndWhatsApp() {
        viewModelScope.launch(Dispatchers.IO) {
            val includeSys = prefs.showSystemApps.first()
            val list = appMgr.loadInstalledApps(includeSys)
            repo.syncApplications(list)
            _whatsAppStatuses.value = waMgr.getStatuses()
        }
    }

    fun toggleShowSystemApps(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setShowSystemApps(enabled)
            repo.upsertSetting("show_system_apps", enabled.toString())
            refreshAppsAndWhatsApp()
        }
    }

    fun toggleAutoReconnect(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setAutoReconnect(enabled)
            repo.upsertSetting("vpn_auto_reconnect", enabled.toString())
        }
    }

    fun saveDefaultDns(dns: String) {
        if (!Formatters.isValidIpv4(dns)) {
            _bannerMessage.value = "Alamat IPv4 DNS tidak valid."
            return
        }
        viewModelScope.launch {
            prefs.setDefaultDns(dns)
            repo.upsertSetting("default_dns", dns.trim())
            _bannerMessage.value = "DNS default disimpan: ${dns.trim()}"
        }
    }

    fun launchPackage(pkg: String) {
        appMgr.launchApp(pkg)
            .onSuccess { viewModelScope.launch { repo.logSession("APPS", "LAUNCH", pkg, "OK") } }
            .onFailure { _bannerMessage.value = it.message ?: "Gagal membuka $pkg" }
    }

    fun openAppDetails(pkg: String) {
        appMgr.openAppDetails(pkg).onFailure { _bannerMessage.value = it.message }
    }

    fun openOfficialUrl(url: String) {
        appMgr.openUrl(url).onFailure { _bannerMessage.value = it.message }
    }

    // ---- Environment, Multi-User & Profiles ----
    fun provisionIntent(): Intent = envMgr.createProvisionIntent()
    fun adminActivationIntent(): Intent = envMgr.createAdminActivationIntent()

    fun createLocalProfileRecord(name: String, type: String) {
        if (name.isBlank()) {
            _bannerMessage.value = "Nama profil wajib diisi."
            return
        }
        viewModelScope.launch {
            val id = repo.createProfile("primary", name, type.ifBlank { "LOCAL_LABEL" })
            repo.setActiveProfile(id)
            repo.logSession("SPACE", "CREATE_PROFILE", "$name ($type)", "OK")
            _bannerMessage.value = "Catatan profil \"$name\" disimpan di database lokal."
        }
    }

    fun createNativeSecondaryUser(name: String, skipSetup: Boolean, leaveSystemApps: Boolean) {
        if (name.isBlank()) {
            _bannerMessage.value = "Nama user baru wajib diisi."
            return
        }
        _bannerMessage.value = "Membuat user Android \"$name\"..."
        viewModelScope.launch(Dispatchers.IO) {
            val res = envMgr.createSecondaryUser(name, skipSetup, leaveSystemApps)
            res.onSuccess { serial ->
                val id = repo.createProfile("primary", name.trim(), "SECONDARY_USER:#$serial")
                repo.setActiveProfile(id)
                repo.logSession("SPACE", "CREATE_USER_NATIVE", "${name.trim()} (#$serial)", "OK")
                _bannerMessage.value = "User baru \"${name.trim()}\" berhasil dibuat (Serial #$serial)!"
                refreshAll()
            }.onFailure {
                repo.logSession("SPACE", "CREATE_USER_NATIVE", it.message ?: "Gagal", "BLOCKED")
                _bannerMessage.value = it.message ?: "Gagal membuat user baru."
            }
        }
    }

    fun switchToSystemUser(userSerial: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            envMgr.switchToUser(userSerial)
                .onSuccess {
                    repo.logSession("SPACE", "SWITCH_USER", "Serial #$userSerial", "OK")
                    _bannerMessage.value = "Berpindah ke User #$userSerial..."
                }
                .onFailure {
                    _bannerMessage.value = it.message ?: "Gagal berpindah user."
                }
        }
    }

    fun removeSystemUser(userSerial: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            envMgr.removeSecondaryUser(userSerial)
                .onSuccess {
                    repo.logSession("SPACE", "REMOVE_USER", "Serial #$userSerial", "OK")
                    _bannerMessage.value = "User #$userSerial dihapus."
                    refreshAll()
                }
                .onFailure {
                    _bannerMessage.value = it.message ?: "Gagal menghapus user #$userSerial."
                }
        }
    }

    fun launchAppInProfile(entry: ProfileAppEntry) {
        envMgr.launchInProfile(entry.userSerial, entry.packageName, entry.activityClassName)
            .onSuccess {
                viewModelScope.launch {
                    repo.logSession("SPACE", "LAUNCH_PROFILE_APP", "${entry.userLabel}: ${entry.packageName}", "OK")
                }
            }
            .onFailure {
                _bannerMessage.value = it.message ?: "Tidak dapat membuka ${entry.label} di ${entry.userLabel}."
            }
    }

    fun launchPackageInProfile(userSerial: Long, pkg: String) {
        envMgr.launchPackageInProfile(userSerial, pkg)
            .onSuccess {
                viewModelScope.launch {
                    repo.logSession("SPACE", "LAUNCH_PROFILE_APP", "Profil #$userSerial: $pkg", "OK")
                }
            }
            .onFailure {
                _bannerMessage.value = it.message ?: "Gagal membuka $pkg di Profil #$userSerial."
            }
    }

    fun setManagedAppHidden(pkg: String, hidden: Boolean) {
        if (pkg.isBlank()) {
            _bannerMessage.value = "Masukkan package name terlebih dahulu."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            envMgr.setManagedAppHidden(pkg.trim(), hidden)
                .onSuccess { ok ->
                    val act = if (hidden) "disembunyikan" else "ditampilkan"
                    repo.logSession("SPACE", "APP_VISIBILITY", "${pkg.trim()} -> $act ($ok)", if (ok) "OK" else "WARN")
                    _bannerMessage.value = if (ok) "${pkg.trim()} berhasil $act." else "Sistem tidak mengubah status ${pkg.trim()}."
                    refreshAll()
                }
                .onFailure {
                    _bannerMessage.value = it.message
                }
        }
    }

    fun openUserSettings() {
        envMgr.openUserSettings().onFailure { _bannerMessage.value = it.message }
    }

    fun openDeveloperSettings() {
        envMgr.openDeveloperSettings().onFailure { _bannerMessage.value = it.message }
    }

    fun openAccountsSettings() {
        envMgr.openAccountsSettings().onFailure { _bannerMessage.value = it.message }
    }

    fun logAdbCommandAction(action: String, detail: String) {
        viewModelScope.launch {
            repo.logSession("SPACE", action, detail, "OK")
        }
    }

    fun inspectProfile(profile: ProfileEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val env = envMgr.inspect()
            val entries = envMgr.listProfileAppEntries()
            _environment.value = env
            _profileAppEntries.value = entries
            _profileApps.value = entries.map { "${it.userLabel}: ${it.label} (${it.packageName})" }
            repo.markProfileInspected(profile)
            repo.setActiveProfile(profile.id)
            repo.logSession("SPACE", "INSPECT_PROFILE", profile.profileName, "OK")
            _bannerMessage.value = "Profil ${profile.profileName}: ${env.profileCount} user profile, ${entries.size} entri aplikasi."
        }
    }

    fun deleteProfileRecord(id: Long, name: String) {
        viewModelScope.launch {
            repo.deleteProfile(id)
            repo.logSession("SPACE", "DELETE_PROFILE", name, "OK")
            _bannerMessage.value = "Catatan profil \"$name\" dihapus."
        }
    }

    fun resetProfileAppData(pkg: String) {
        if (pkg.isBlank()) {
            _bannerMessage.value = "Masukkan package name terlebih dahulu."
            return
        }
        viewModelScope.launch {
            val res = envMgr.clearProfileAppData(pkg.trim())
            res.onSuccess {
                repo.logSession("SPACE", "RESET_APP_DATA", pkg.trim(), "OK")
                _bannerMessage.value = it
            }.onFailure {
                repo.logSession("SPACE", "RESET_APP_DATA", pkg.trim(), "BLOCKED")
                _bannerMessage.value = it.message
            }
        }
    }

    fun wipeManagedProfile() {
        envMgr.removeManagedProfile()
            .onSuccess { viewModelScope.launch { repo.logSession("SPACE", "REMOVE_WORK_PROFILE", "wipeData(0)", "OK") } }
            .onFailure { _bannerMessage.value = it.message }
    }

    // ---- VPN ----
    fun saveVpnProfile(
        id: Long,
        name: String,
        protocol: String,
        host: String,
        portStr: String,
        dns: String,
        tunnelAddr: String,
        rawConfig: String,
        autoRec: Boolean
    ) {
        val port = portStr.toIntOrNull() ?: 0
        when {
            name.isBlank() -> { _bannerMessage.value = "Nama profil VPN wajib diisi."; return }
            !Formatters.isValidHost(host) -> { _bannerMessage.value = "Server host VPN tidak valid."; return }
            !Formatters.isValidPort(port) -> { _bannerMessage.value = "Port VPN harus 1–65535."; return }
            !Formatters.isValidIpv4(dns) -> { _bannerMessage.value = "DNS harus berupa alamat IPv4 valid."; return }
        }
        viewModelScope.launch {
            val savedId = repo.saveVpnConfig(id, name, protocol, host, port, dns, tunnelAddr, rawConfig, autoRec)
            repo.setActiveVpnConfig(savedId)
            repo.logSession("VPN", "SAVE_CONFIG", "$name ($host:$port)", "OK")
            _bannerMessage.value = "Profil VPN \"$name\" disimpan terenkripsi."
        }
    }

    fun importVpnConfigText(nameHint: String, raw: String) {
        val parsed = VpnConfigParser.parse(nameHint, raw)
        viewModelScope.launch {
            val host = parsed.serverHost.ifBlank { "1.1.1.1" }
            val savedId = repo.saveVpnConfig(
                0L, parsed.name, parsed.protocol, host, parsed.serverPort,
                parsed.dnsServer, parsed.tunnelAddress, parsed.rawConfig, autoReconnect.value
            )
            repo.setActiveVpnConfig(savedId)
            repo.logSession("VPN", "IMPORT_CONFIG", "${parsed.name} [${parsed.protocol}]", "OK")
            _bannerMessage.value = parsed.note
        }
    }

    fun deleteVpnProfile(cfg: VpnConfigurationEntity) {
        viewModelScope.launch {
            repo.deleteVpnConfig(cfg)
            repo.logSession("VPN", "DELETE_CONFIG", cfg.name, "OK")
        }
    }

    fun runVpnDiagnostics(host: String, port: Int, dns: String) {
        viewModelScope.launch {
            _diagnosticsText.value = "Menguji $host:$port & DNS $dns..."
            val res = VpnDiagnostics.run(host, port, dns)
            _diagnosticsText.value = res.summary
            repo.logSession("VPN", "DIAGNOSTICS", res.summary, if (res.hostReachable && res.dnsReachable) "OK" else "WARN")
        }
    }

    fun connectVpn(cfg: VpnConfigurationEntity?) {
        val ctx = container.appContext
        val intent = Intent(ctx, MarkaliVpnService::class.java).apply {
            action = MarkaliVpnService.ACTION_CONNECT
            putExtra(MarkaliVpnService.EXTRA_PROFILE_NAME, cfg?.name ?: "MARKALI Quick DNS")
            putExtra(MarkaliVpnService.EXTRA_SERVER_HOST, cfg?.serverHost ?: defaultDns.value)
            putExtra(MarkaliVpnService.EXTRA_SERVER_PORT, cfg?.serverPort ?: 53)
            putExtra(MarkaliVpnService.EXTRA_DNS_SERVER, cfg?.dnsServer ?: defaultDns.value)
            putExtra(MarkaliVpnService.EXTRA_TUNNEL_ADDR, cfg?.tunnelAddress ?: "10.88.0.2")
            putExtra(MarkaliVpnService.EXTRA_PROTOCOL, cfg?.protocol ?: "DNS_TUNNEL")
            putExtra(MarkaliVpnService.EXTRA_AUTO_RECONNECT, cfg?.autoReconnect ?: autoReconnect.value)
        }
        ContextCompat.startForegroundService(ctx, intent)
        viewModelScope.launch {
            if (cfg != null) repo.updateVpnStatus(cfg.id, "Menghubungkan")
            repo.logSession("VPN", "CONNECT", cfg?.name ?: "Quick DNS ${defaultDns.value}", "OK")
        }
    }

    fun disconnectVpn() {
        val ctx = container.appContext
        ctx.startService(Intent(ctx, MarkaliVpnService::class.java).apply { action = MarkaliVpnService.ACTION_DISCONNECT })
        viewModelScope.launch { repo.logSession("VPN", "DISCONNECT", "Diminta pengguna", "OK") }
    }

    // ---- Proxy ----
    fun saveProxyProfile(
        id: Long,
        name: String,
        protocol: String,
        host: String,
        portStr: String,
        username: String,
        plainPassword: String,
        localPortStr: String
    ) {
        val port = portStr.toIntOrNull() ?: 0
        val lPort = localPortStr.toIntOrNull() ?: 10808
        when {
            name.isBlank() -> { _bannerMessage.value = "Nama proxy wajib diisi."; return }
            !Formatters.isValidHost(host) -> { _bannerMessage.value = "Host proxy tidak valid."; return }
            !Formatters.isValidPort(port) -> { _bannerMessage.value = "Port proxy harus 1–65535."; return }
            lPort !in 1024..65535 -> { _bannerMessage.value = "Local relay port harus 1024–65535."; return }
        }
        viewModelScope.launch {
            val savedId = repo.saveProxy(id, name, protocol, host, port, username, plainPassword, lPort)
            repo.selectProxy(savedId)
            repo.logSession("PROXY", "SAVE_PROXY", "$name ($protocol $host:$port)", "OK")
            _bannerMessage.value = "Proxy \"$name\" disimpan (password terenkripsi Keystore)."
        }
    }

    fun deleteProxyProfile(cfg: ProxyConfigurationEntity) {
        viewModelScope.launch {
            repo.deleteProxy(cfg)
            repo.logSession("PROXY", "DELETE_PROXY", cfg.name, "OK")
        }
    }

    fun testProxyProfile(cfg: ProxyConfigurationEntity) {
        viewModelScope.launch {
            val pass = repo.decryptSecret(cfg.encryptedPassword)
            _bannerMessage.value = "Menguji ${cfg.name} (${cfg.protocol})..."
            val res = ProxyTester.test(cfg.protocol, cfg.host, cfg.port, cfg.username, pass)
            repo.updateProxyTest(cfg.id, res.latencyMs, res.message)
            repo.logSession("PROXY", "TEST_PROXY", "${cfg.name}: ${res.message}", if (res.ok) "OK" else "FAIL")
            _bannerMessage.value = "${cfg.name}: ${res.message}"
        }
    }

    fun startProxyRelay(cfg: ProxyConfigurationEntity) {
        val ctx = container.appContext
        val pass = repo.decryptSecret(cfg.encryptedPassword)
        val intent = Intent(ctx, LocalProxyRelayService::class.java).apply {
            action = LocalProxyRelayService.ACTION_START
            putExtra(LocalProxyRelayService.EXTRA_NAME, cfg.name)
            putExtra(LocalProxyRelayService.EXTRA_PROTOCOL, cfg.protocol)
            putExtra(LocalProxyRelayService.EXTRA_HOST, cfg.host)
            putExtra(LocalProxyRelayService.EXTRA_PORT, cfg.port)
            putExtra(LocalProxyRelayService.EXTRA_USER, cfg.username)
            putExtra(LocalProxyRelayService.EXTRA_PASS, pass)
            putExtra(LocalProxyRelayService.EXTRA_LOCAL_PORT, cfg.localPort)
        }
        ContextCompat.startForegroundService(ctx, intent)
        viewModelScope.launch {
            repo.selectProxy(cfg.id)
            repo.logSession("PROXY", "START_RELAY", "127.0.0.1:${cfg.localPort} -> ${cfg.host}:${cfg.port}", "OK")
        }
    }

    fun stopProxyRelay() {
        val ctx = container.appContext
        ctx.startService(Intent(ctx, LocalProxyRelayService::class.java).apply { action = LocalProxyRelayService.ACTION_STOP })
        viewModelScope.launch { repo.logSession("PROXY", "STOP_RELAY", "Diminta pengguna", "OK") }
    }

    fun clearSessionHistory() {
        viewModelScope.launch {
            repo.clearSessions()
            _bannerMessage.value = "Log sesi dibersihkan."
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(container) as T
    }
}
