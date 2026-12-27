package com.markali.space.presentation.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.markali.space.core.Formatters
import com.markali.space.data.local.entities.ProxyConfigurationEntity
import com.markali.space.data.local.entities.VpnConfigurationEntity
import com.markali.space.domain.ProxyRuntimeState
import com.markali.space.domain.VpnRuntimeState
import com.markali.space.presentation.components.InfoLine
import com.markali.space.presentation.components.MarkaliCard
import com.markali.space.presentation.components.StatusPill
import com.markali.space.presentation.theme.MarkaliColors

@Composable
fun NetworkScreen(
    subTab: Int,
    onSelectSubTab: (Int) -> Unit,
    vpnState: VpnRuntimeState,
    vpnConfigs: List<VpnConfigurationEntity>,
    diagnosticsText: String,
    defaultDns: String,
    autoReconnect: Boolean,
    proxyState: ProxyRuntimeState,
    proxies: List<ProxyConfigurationEntity>,
    onConnectVpn: (VpnConfigurationEntity?) -> Unit,
    onDisconnectVpn: () -> Unit,
    onImportVpnFile: () -> Unit,
    onSaveVpn: (Long, String, String, String, String, String, String, String, Boolean) -> Unit,
    onDeleteVpn: (VpnConfigurationEntity) -> Unit,
    onRunDiagnostics: (String, Int, String) -> Unit,
    onSaveProxy: (Long, String, String, String, String, String, String, String) -> Unit,
    onDeleteProxy: (ProxyConfigurationEntity) -> Unit,
    onTestProxy: (ProxyConfigurationEntity) -> Unit,
    onStartProxy: (ProxyConfigurationEntity) -> Unit,
    onStopProxy: () -> Unit
) {
    var showVpnDialog by remember { mutableStateOf(false) }
    var editingProxy by remember { mutableStateOf<ProxyConfigurationEntity?>(null) }
    var showProxyDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = subTab,
            containerColor = MarkaliColors.Surface,
            indicator = { pos ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(pos[subTab]),
                    color = MarkaliColors.EmeraldBright
                )
            }
        ) {
            Tab(selected = subTab == 0, onClick = { onSelectSubTab(0) }, text = { Text("VPN Service") })
            Tab(selected = subTab == 1, onClick = { onSelectSubTab(1) }, text = { Text("Proxy Relay") })
        }

        Crossfade(targetState = subTab, label = "net_tab") { tab ->
            if (tab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Spacer(Modifier.height(6.dp)) }
                    item {
                        MarkaliCard(borderColor = if (vpnState.connected) MarkaliColors.Emerald else MarkaliColors.Border) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("ANDROID VPNSERVICE", style = MaterialTheme.typography.titleMedium, color = MarkaliColors.EmeraldBright)
                                StatusPill(
                                    label = when {
                                        vpnState.connected -> "Terhubung"
                                        vpnState.reconnecting -> "Rekoneksi"
                                        vpnState.connecting -> "Menghubungkan"
                                        else -> "Offline"
                                    },
                                    active = vpnState.connected,
                                    warn = vpnState.connecting || vpnState.reconnecting
                                )
                            }
                            InfoLine("Profil", vpnState.activeProfileName.ifBlank { "Quick DNS ($defaultDns)" })
                            InfoLine("Durasi", Formatters.formatDuration(vpnState.durationSec))
                            InfoLine("DNS Queries Forwarded", vpnState.dnsQueriesForwarded.toString())
                            InfoLine("Protokol", vpnState.protocol)
                            Text(vpnState.diagnosticsNote, style = MaterialTheme.typography.labelSmall)
                            vpnState.lastError?.let {
                                Text("Error: $it", style = MaterialTheme.typography.labelSmall, color = MarkaliColors.Danger)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (vpnState.connected || vpnState.connecting) {
                                    Button(
                                        onClick = onDisconnectVpn,
                                        colors = ButtonDefaults.buttonColors(containerColor = MarkaliColors.Danger),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = null)
                                        Text("  Disconnect")
                                    }
                                } else {
                                    Button(onClick = { onConnectVpn(vpnConfigs.firstOrNull { it.isActive }) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                        Text("  Connect VPN")
                                    }
                                }
                                OutlinedButton(onClick = {
                                    val cfg = vpnConfigs.firstOrNull { it.isActive }
                                    onRunDiagnostics(cfg?.serverHost ?: defaultDns, cfg?.serverPort ?: 53, cfg?.dnsServer ?: defaultDns)
                                }) {
                                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null)
                                    Text("  Uji")
                                }
                            }
                            Text("Diagnostik: $diagnosticsText", style = MaterialTheme.typography.labelSmall, color = MarkaliColors.TextMuted)
                        }
                    }

                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onImportVpnFile, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.FileOpen, contentDescription = null)
                                Text("  Import .conf/.ovpn")
                            }
                            Button(onClick = { showVpnDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Text("  Tambah")
                            }
                        }
                    }

                    items(vpnConfigs, key = { it.id }) { cfg ->
                        MarkaliCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cfg.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${cfg.protocol} • ${cfg.serverHost}:${cfg.serverPort} • DNS ${cfg.dnsServer}", style = MaterialTheme.typography.labelSmall)
                                }
                                if (cfg.isActive) StatusPill("Dipilih", active = true)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onConnectVpn(cfg) }, modifier = Modifier.weight(1f)) { Text("Connect") }
                                OutlinedButton(onClick = { onRunDiagnostics(cfg.serverHost, cfg.serverPort, cfg.dnsServer) }) { Text("Uji") }
                                IconButton(onClick = { onDeleteVpn(cfg) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = MarkaliColors.Danger)
                                }
                            }
                        }
                    }

                    item {
                        MarkaliCard {
                            Text("Batas Protokol Jujur", style = MaterialTheme.typography.titleSmall, color = MarkaliColors.Warning)
                            Text("Mode tunnel aktif adalah VpnService DNS Tunnel (IPv4 UDP/53 dengan socket protect). File WireGuard (.conf) dan OpenVPN (.ovpn) diparsing dan disimpan terenkripsi Keystore; handshake kripto penuh memerlukan library native eksternal.", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Spacer(Modifier.height(6.dp)) }
                    item {
                        MarkaliCard(borderColor = if (proxyState.running) MarkaliColors.Emerald else MarkaliColors.Border) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("LOCAL PROXY RELAY", style = MaterialTheme.typography.titleMedium, color = MarkaliColors.EmeraldBright)
                                StatusPill(if (proxyState.running) "Aktif" else "Offline", active = proxyState.running)
                            }
                            InfoLine("Bind Lokal", if (proxyState.running) "${proxyState.localBindAddress}:${proxyState.localPort}" else "-")
                            InfoLine("Upstream", if (proxyState.running) "${proxyState.protocol} ${proxyState.upstreamHost}:${proxyState.upstreamPort}" else "-")
                            InfoLine("Koneksi Aktif", proxyState.activeConnections.toString())
                            proxyState.lastError?.let {
                                Text("Error: $it", style = MaterialTheme.typography.labelSmall, color = MarkaliColors.Danger)
                            }
                            if (proxyState.running) {
                                Button(
                                    onClick = onStopProxy,
                                    colors = ButtonDefaults.buttonColors(containerColor = MarkaliColors.Danger),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null)
                                    Text("  Disconnect Relay")
                                }
                            }
                            Text(
                                "Perbedaan Jaringan: Proxy Relay ini berjalan di 127.0.0.1:<port> untuk aplikasi yang mendukung HTTP/CONNECT proxy (level aplikasi), terpisah dari routing interface TUN milik VpnService.",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    item {
                        Button(onClick = { editingProxy = null; showProxyDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Text("  Add Proxy (HTTP / HTTPS / SOCKS5)")
                        }
                    }

                    items(proxies, key = { it.id }) { p ->
                        MarkaliCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${p.protocol} • ${p.host}:${p.port} • Lokal :${p.localPort}", style = MaterialTheme.typography.labelSmall)
                                    Text("Status: ${p.lastStatus}", style = MaterialTheme.typography.labelSmall, color = MarkaliColors.EmeraldBright)
                                }
                                IconButton(onClick = { editingProxy = p; showProxyDialog = true }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                                }
                                IconButton(onClick = { onDeleteProxy(p) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = MarkaliColors.Danger)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onStartProxy(p) }, modifier = Modifier.weight(1f)) { Text("Connect") }
                                OutlinedButton(onClick = { onTestProxy(p) }) { Text("Test") }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showVpnDialog) {
        var name by remember { mutableStateOf("DNS Guard") }
        var host by remember { mutableStateOf(defaultDns) }
        var port by remember { mutableStateOf("53") }
        var dns by remember { mutableStateOf(defaultDns) }
        var autoRec by remember { mutableStateOf(autoReconnect) }
        AlertDialog(
            onDismissRequest = { showVpnDialog = false },
            title = { Text("Tambah Profil VPN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama") }, singleLine = true)
                    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Server Host") }, singleLine = true)
                    OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = dns, onValueChange = { dns = it }, label = { Text("DNS IPv4") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Auto-Reconnect")
                        Switch(checked = autoRec, onCheckedChange = { autoRec = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveVpn(0L, name, "DNS_TUNNEL", host, port, dns, "10.88.0.2", "", autoRec)
                    showVpnDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showVpnDialog = false }) { Text("Batal") } }
        )
    }

    if (showProxyDialog) {
        val base = editingProxy
        var name by remember(base) { mutableStateOf(base?.name.orEmpty()) }
        var protocol by remember(base) { mutableStateOf(base?.protocol ?: "HTTP") }
        var host by remember(base) { mutableStateOf(base?.host.orEmpty()) }
        var port by remember(base) { mutableStateOf((base?.port ?: 8080).toString()) }
        var user by remember(base) { mutableStateOf(base?.username.orEmpty()) }
        var pass by remember(base) { mutableStateOf("") }
        var localPort by remember(base) { mutableStateOf((base?.localPort ?: 10808).toString()) }

        AlertDialog(
            onDismissRequest = { showProxyDialog = false },
            title = { Text(if (base == null) "Tambah Proxy" else "Edit Proxy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("HTTP", "HTTPS", "SOCKS5").forEach { proto ->
                            FilterChip(selected = protocol == proto, onClick = { protocol = proto }, label = { Text(proto) })
                        }
                    }
                    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host / IP") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = localPort, onValueChange = { localPort = it }, label = { Text("Local Port") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username (opsional)") }, singleLine = true)
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text(if (base == null) "Password (opsional)" else "Password baru (kosong = tetap)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveProxy(base?.id ?: 0L, name, protocol, host, port, user, pass, localPort)
                    showProxyDialog = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showProxyDialog = false }) { Text("Batal") } }
        )
    }
}
