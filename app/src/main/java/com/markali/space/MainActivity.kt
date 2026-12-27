package com.markali.space

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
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
    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as MarkaliSpaceApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MarkaliTheme {
                MarkaliSpaceRoot(viewModel)
            }
        }
    }
}

private fun copyTextToClipboard(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun sharePlainText(ctx: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(send, "Bagikan Script User Baru").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    ctx.startActivity(chooser)
}

@Composable
private fun MarkaliSpaceRoot(vm: MainViewModel) {
    val ctx = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val appsSubTab by vm.appsSubTab.collectAsStateWithLifecycle()
    val networkSubTab by vm.networkSubTab.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val waStatuses by vm.whatsAppStatuses.collectAsStateWithLifecycle()
    val environment by vm.environment.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val profileAppEntries by vm.profileAppEntries.collectAsStateWithLifecycle()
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
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()

    var pendingVpn by remember { mutableStateOf<VpnConfigurationEntity?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val vpnPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            vm.connectVpn(pendingVpn)
        } else {
            vm.notifyMessage("Izin VPN ditolak pengguna.")
        }
    }

    val provisionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.refreshAll()
    }

    val importVpnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Imported VPN"
                vm.importVpnConfigText(name, text)
            }.onFailure {
                vm.notifyMessage("Gagal membaca file konfigurasi: ${it.message}")
            }
        }
    }

    LaunchedEffect(bannerMessage) {
        bannerMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearBanner()
        }
    }

    fun requestVpnConnect(cfg: VpnConfigurationEntity?) {
        val prepareIntent = VpnService.prepare(ctx)
        if (prepareIntent != null) {
            pendingVpn = cfg
            vpnPermLauncher.launch(prepareIntent)
        } else {
            vm.connectVpn(cfg)
        }
    }

    Scaffold(
        containerColor = MarkaliColors.Bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = MarkaliColors.Surface) {
                Destination.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = selectedTab == dest,
                        onClick = { vm.navigate(dest) },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MarkaliColors.EmeraldBright,
                            selectedTextColor = MarkaliColors.EmeraldBright,
                            indicatorColor = MarkaliColors.EmeraldDim,
                            unselectedIconColor = MarkaliColors.TextMuted,
                            unselectedTextColor = MarkaliColors.TextMuted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            AnimatedVisibility(visible = vpnState.connected || proxyState.running) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    val msg = buildList {
                        if (vpnState.connected) add("VPN aktif (${vpnState.dnsServer})")
                        if (proxyState.running) add("Proxy :${proxyState.localPort}")
                    }.joinToString(" • ")
                    Text(msg, color = MarkaliColors.EmeraldBright)
                }
            }

            Crossfade(targetState = selectedTab, label = "main_nav") { dest ->
                when (dest) {
                    Destination.HOME -> HomeScreen(
                        device = deviceInfo,
                        environment = environment,
                        whatsAppStatuses = waStatuses,
                        vpn = vpnState,
                        proxy = proxyState,
                        sessions = sessions,
                        onRefresh = vm::refreshAll,
                        onNavigate = { target, appSub, netSub -> vm.navigate(target, appSub, netSub) }
                    )
                    Destination.APPS -> AppsScreen(
                        subTab = appsSubTab,
                        onSelectSubTab = vm::setAppsSubTab,
                        apps = apps,
                        whatsAppStatuses = waStatuses,
                        showSystemApps = showSystemApps,
                        onToggleSystem = vm::toggleShowSystemApps,
                        onRefresh = vm::refreshAppsAndWhatsApp,
                        onLaunch = vm::launchPackage,
                        onOpenDetails = vm::openAppDetails,
                        onOpenUrl = vm::openOfficialUrl
                    )
                    Destination.SPACE -> SpaceScreen(
                        environment = environment,
                        profiles = profiles,
                        profileAppEntries = profileAppEntries,
                        onRefresh = vm::refreshAll,
                        onRequestProvision = {
                            runCatching { provisionLauncher.launch(vm.provisionIntent()) }
                                .onFailure { vm.notifyMessage("Provisioning tidak tersedia: ${it.message}") }
                        },
                        onRequestAdmin = {
                            runCatching { provisionLauncher.launch(vm.adminActivationIntent()) }
                                .onFailure { vm.notifyMessage("Aktivasi Device Admin gagal: ${it.message}") }
                        },
                        onCreateProfile = vm::createLocalProfileRecord,
                        onCreateNativeUser = vm::createNativeSecondaryUser,
                        onSwitchUser = vm::switchToSystemUser,
                        onRemoveUser = vm::removeSystemUser,
                        onLaunchProfileApp = vm::launchAppInProfile,
                        onLaunchPackageInProfile = vm::launchPackageInProfile,
                        onOpenUserSettings = vm::openUserSettings,
                        onOpenDevSettings = vm::openDeveloperSettings,
                        onOpenAccountsSettings = vm::openAccountsSettings,
                        onCopyText = { label, text ->
                            runCatching {
                                copyTextToClipboard(ctx, label, text)
                                vm.logAdbCommandAction("COPY_CMD", label)
                                vm.notifyMessage("$label disalin ke clipboard — paste di Termux.")
                            }.onFailure {
                                vm.notifyMessage("Gagal menyalin: ${it.message}")
                            }
                        },
                        onShareText = { text ->
                            runCatching {
                                sharePlainText(ctx, text)
                                vm.logAdbCommandAction("SHARE_CMD", "Script User Baru")
                            }.onFailure {
                                vm.notifyMessage("Gagal membagikan: ${it.message}")
                            }
                        },
                        onInspectProfile = vm::inspectProfile,
                        onDeleteProfile = vm::deleteProfileRecord,
                        onResetAppData = vm::resetProfileAppData,
                        onSetAppHidden = vm::setManagedAppHidden,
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
                        onConnectVpn = { requestVpnConnect(it) },
                        onDisconnectVpn = vm::disconnectVpn,
                        onImportVpnFile = { importVpnLauncher.launch(arrayOf("text/*", "application/json", "*/*")) },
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
                        onRefresh = vm::refreshAll,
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
