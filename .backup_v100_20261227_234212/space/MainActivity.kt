package com.markali.space

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.markali.space.data.local.entities.VpnConfigurationEntity
import com.markali.space.presentation.MainViewModel
import com.markali.space.presentation.navigation.Destination
import com.markali.space.presentation.screens.AppsScreen
import com.markali.space.presentation.screens.HomeScreen
import com.markali.space.presentation.screens.NetworkScreen
import com.markali.space.presentation.screens.SettingsScreen
import com.markali.space.presentation.screens.SpaceScreen
import com.markali.space.presentation.theme.MarkaliColors
import com.markali.space.presentation.theme.MarkaliTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels {
        val app = application as MarkaliSpaceApp
        MainViewModel.Factory(app.container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MarkaliTheme {
                MarkaliSpaceRoot(vm)
            }
        }
    }
}

@Composable
private fun MarkaliBottomBar(
    current: Destination,
    onSelect: (Destination) -> Unit
) {
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MarkaliColors.EmeraldBright,
        selectedTextColor = MarkaliColors.EmeraldBright,
        indicatorColor = MarkaliColors.EmeraldDim,
        unselectedIconColor = MarkaliColors.TextMuted,
        unselectedTextColor = MarkaliColors.TextMuted
    )

    NavigationBar(containerColor = MarkaliColors.Surface) {
        for (tab in Destination.entries) {
            NavigationBarItem(
                selected = current == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                label = { Text(text = tab.label) },
                colors = itemColors
            )
        }
    }
}

@Composable
private fun ActiveNetworkStrip(
    vpnConnected: Boolean,
    dnsServer: String,
    proxyRunning: Boolean,
    proxyPort: Int
) {
    AnimatedVisibility(visible = vpnConnected || proxyRunning) {
        val segments = mutableListOf<String>()
        if (vpnConnected) segments.add("VPN aktif ($dnsServer)")
        if (proxyRunning) segments.add("Proxy :$proxyPort")

        Text(
            text = segments.joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = MarkaliColors.EmeraldBright,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun MarkaliSpaceRoot(vm: MainViewModel) {
    val context = LocalContext.current
    val snackbars = remember { SnackbarHostState() }

    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val appsSubTab by vm.appsSubTab.collectAsStateWithLifecycle()
    val networkSubTab by vm.networkSubTab.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val waStatuses by vm.whatsAppStatuses.collectAsStateWithLifecycle()
    val environment by vm.environment.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val profileApps by vm.profileApps.collectAsStateWithLifecycle()
    val vpnConfigs by vm.vpnConfigs.collectAsStateWithLifecycle()
    val vpnState by vm.vpnState.collectAsStateWithLifecycle()
    val proxies by vm.proxies.collectAsStateWithLifecycle()
    val proxyState by vm.proxyState.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val deviceInfo by vm.deviceInfo.collectAsStateWithLifecycle()
    val autoReconnect by vm.autoReconnect.collectAsStateWithLifecycle()
    val showSystemApps by vm.showSystemApps.collectAsStateWithLifecycle()
    val defaultDns by vm.defaultDns.collectAsStateWithLifecycle()
    val diagnosticsText by vm.diagnosticsText.collectAsStateWithLifecycle()
    val banner by vm.bannerMessage.collectAsStateWithLifecycle()

    var queuedVpn by remember { mutableStateOf<VpnConfigurationEntity?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val vpnPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vm.connectVpn(queuedVpn)
        } else {
            vm.notifyMessage("Izin VPN ditolak pengguna.")
        }
    }

    val adminOrProvisionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        vm.refreshAll()
    }

    val configPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val body = context.contentResolver
                .openInputStream(uri)
                ?.bufferedReader()
                ?.use { reader -> reader.readText() }
                .orEmpty()
            val label = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.substringBeforeLast('.')
                ?.ifBlank { null }
                ?: "Imported VPN"
            vm.importVpnConfigText(label, body)
        }.onFailure { err ->
            vm.notifyMessage("Gagal membaca file konfigurasi: ${err.message}")
        }
    }

    LaunchedEffect(banner) {
        val text = banner ?: return@LaunchedEffect
        snackbars.showSnackbar(text)
        vm.clearBanner()
    }

    val launchVpn: (VpnConfigurationEntity?) -> Unit = { config ->
        val askIntent = VpnService.prepare(context)
        if (askIntent != null) {
            queuedVpn = config
            vpnPermission.launch(askIntent)
        } else {
            vm.connectVpn(config)
        }
    }

    Scaffold(
        containerColor = MarkaliColors.Bg,
        snackbarHost = { SnackbarHost(hostState = snackbars) },
        bottomBar = {
            MarkaliBottomBar(
                current = selectedTab,
                onSelect = { dest -> vm.navigate(dest) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ActiveNetworkStrip(
                vpnConnected = vpnState.connected,
                dnsServer = vpnState.dnsServer,
                proxyRunning = proxyState.running,
                proxyPort = proxyState.localPort
            )

            Crossfade(targetState = selectedTab, label = "tab_fade") { active ->
                when (active) {
                    Destination.HOME -> HomeScreen(
                        device = deviceInfo,
                        environment = environment,
                        whatsAppStatuses = waStatuses,
                        vpn = vpnState,
                        proxy = proxyState,
                        sessions = sessions,
                        onRefresh = { vm.refreshAll() },
                        onNavigate = { target, appSub, netSub ->
                            vm.navigate(target, appSub, netSub)
                        }
                    )

                    Destination.APPS -> AppsScreen(
                        subTab = appsSubTab,
                        onSelectSubTab = vm::setAppsSubTab,
                        apps = apps,
                        whatsAppStatuses = waStatuses,
                        showSystemApps = showSystemApps,
                        onToggleSystem = vm::toggleShowSystemApps,
                        onRefresh = { vm.refreshAppsAndWhatsApp() },
                        onLaunch = vm::launchPackage,
                        onOpenDetails = vm::openAppDetails,
                        onOpenUrl = vm::openOfficialUrl
                    )

                    Destination.SPACE -> SpaceScreen(
                        environment = environment,
                        profiles = profiles,
                        profileApps = profileApps,
                        onRefresh = { vm.refreshAll() },
                        onRequestProvision = {
                            runCatching {
                                adminOrProvisionLauncher.launch(vm.provisionIntent())
                            }.onFailure { err ->
                                vm.notifyMessage("Provisioning tidak tersedia: ${err.message}")
                            }
                        },
                        onRequestAdmin = {
                            runCatching {
                                adminOrProvisionLauncher.launch(vm.adminActivationIntent())
                            }.onFailure { err ->
                                vm.notifyMessage("Aktivasi Device Admin gagal: ${err.message}")
                            }
                        },
                        onCreateProfile = vm::createLocalProfileRecord,
                        onInspectProfile = vm::inspectProfile,
                        onDeleteProfile = vm::deleteProfileRecord,
                        onResetAppData = vm::resetProfileAppData,
                        onWipeWorkProfile = vm::wipeManagedProfile
                    )

                    Destination.NETWORK -> NetworkScreen(
                        subTab = networkSubTab,
                        onSelectSubTab = vm::setNetworkSubTab,
                        vpnState = vpnState,
                        vpnConfigs = vpnConfigs,
                        diagnosticsText = diagnosticsText,
                        defaultDns = defaultDns,
                        autoReconnect = autoReconnect,
                        proxyState = proxyState,
                        proxies = proxies,
                        onConnectVpn = launchVpn,
                        onDisconnectVpn = vm::disconnectVpn,
                        onImportVpnFile = {
                            configPicker.launch(arrayOf("text/*", "application/json", "*/*"))
                        },
                        onSaveVpn = vm::saveVpnProfile,
                        onDeleteVpn = vm::deleteVpnProfile,
                        onRunDiagnostics = vm::runVpnDiagnostics,
                        onSaveProxy = vm::saveProxyProfile,
                        onDeleteProxy = vm::deleteProxyProfile,
                        onTestProxy = vm::testProxyProfile,
                        onStartProxy = vm::startProxyRelay,
                        onStopProxy = vm::stopProxyRelay
                    )

                    Destination.SETTINGS -> SettingsScreen(
                        device = deviceInfo,
                        autoReconnect = autoReconnect,
                        showSystemApps = showSystemApps,
                        defaultDns = defaultDns,
                        sessionCount = sessions.size,
                        onRefresh = { vm.refreshAll() },
                        onToggleAutoReconnect = vm::toggleAutoReconnect,
                        onToggleSystemApps = vm::toggleShowSystemApps,
                        onSaveDns = vm::saveDefaultDns,
                        onClearSessions = vm::clearSessionHistory
                    )
                }
            }
        }
    }
}
