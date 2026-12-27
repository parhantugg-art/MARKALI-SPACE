package com.markali.space.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.markali.space.core.Formatters
import com.markali.space.data.local.entities.SessionEntity
import com.markali.space.domain.DeviceInfoSnapshot
import com.markali.space.domain.EnvironmentSnapshot
import com.markali.space.domain.ProxyRuntimeState
import com.markali.space.domain.VpnRuntimeState
import com.markali.space.domain.WhatsAppStatus
import com.markali.space.presentation.components.MarkaliCard
import com.markali.space.presentation.components.MenuTile
import com.markali.space.presentation.components.StatusMiniCard
import com.markali.space.presentation.components.StatusPill
import com.markali.space.presentation.navigation.Destination
import com.markali.space.presentation.theme.MarkaliColors

@Composable
fun HomeScreen(
    device: DeviceInfoSnapshot,
    environment: EnvironmentSnapshot,
    whatsAppStatuses: List<WhatsAppStatus>,
    vpn: VpnRuntimeState,
    proxy: ProxyRuntimeState,
    sessions: List<SessionEntity>,
    onRefresh: () -> Unit,
    onNavigate: (Destination, Int?, Int?) -> Unit
) {
    val wa = whatsAppStatuses.firstOrNull { it.packageName == "com.whatsapp" }
    val waBiz = whatsAppStatuses.firstOrNull { it.packageName == "com.whatsapp.w4b" }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(6.dp)) }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(MarkaliColors.EmeraldDim, MarkaliColors.Surface)
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("MARKALI SPACE", style = MaterialTheme.typography.headlineSmall, color = MarkaliColors.EmeraldBright)
                            Text("v${device.appVersionName} • Multi-User & Environment Manager", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = MarkaliColors.EmeraldBright)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill("${device.manufacturer} ${device.model}", active = true)
                        StatusPill("Android ${device.androidVersion} (API ${device.sdkInt})", active = false, warn = device.sdkInt >= 35)
                    }
                }
            }
        }

        item {
            Text("STATUS SISTEM", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusMiniCard(
                    title = "WhatsApp",
                    value = if (wa?.installedInCurrentProfile == true) "v${wa.versionName}" else "Tidak ada",
                    icon = Icons.Rounded.Chat,
                    active = wa?.installedInCurrentProfile == true,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Destination.APPS, 1, null) }
                )
                StatusMiniCard(
                    title = "WA Business",
                    value = if (waBiz?.installedInCurrentProfile == true) "v${waBiz.versionName}" else "Tidak ada",
                    icon = Icons.Rounded.Chat,
                    active = waBiz?.installedInCurrentProfile == true,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Destination.APPS, 1, null) }
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusMiniCard(
                    title = "Environment",
                    value = when {
                        environment.isDeviceOwner -> "DO • ${environment.profileCount} User"
                        environment.isManagedProfileOwner -> "Work Profile"
                        else -> "${environment.profileCount} Profil"
                    },
                    icon = Icons.Rounded.Workspaces,
                    active = environment.isManagedProfileOwner || environment.isDeviceOwner,
                    warn = environment.workProfileSupported && !environment.isManagedProfileOwner,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Destination.SPACE, null, null) }
                )
                StatusMiniCard(
                    title = "VPN",
                    value = if (vpn.connected) Formatters.formatDuration(vpn.durationSec) else "Offline",
                    icon = Icons.Rounded.Shield,
                    active = vpn.connected,
                    warn = vpn.connecting,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Destination.NETWORK, null, 0) }
                )
                StatusMiniCard(
                    title = "Proxy",
                    value = if (proxy.running) ":${proxy.localPort}" else "Offline",
                    icon = Icons.Rounded.Router,
                    active = proxy.running,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Destination.NETWORK, null, 1) }
                )
            }
        }

        item {
            Text("MENU UTAMA", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuTile("Application", "Daftar & launch app", Icons.Rounded.Apps, Modifier.weight(1f)) {
                        onNavigate(Destination.APPS, 0, null)
                    }
                    MenuTile("Environment", "User Baru & Profil", Icons.Rounded.Workspaces, Modifier.weight(1f)) {
                        onNavigate(Destination.SPACE, null, null)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuTile("VPN Manager", "DNS Tunnel & config", Icons.Rounded.Shield, Modifier.weight(1f)) {
                        onNavigate(Destination.NETWORK, null, 0)
                    }
                    MenuTile("Proxy Manager", "HTTP/HTTPS/SOCKS5", Icons.Rounded.Public, Modifier.weight(1f)) {
                        onNavigate(Destination.NETWORK, null, 1)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuTile("Device Info", "RAM, ROM, SDK", Icons.Rounded.Smartphone, Modifier.weight(1f)) {
                        onNavigate(Destination.SETTINGS, null, null)
                    }
                    MenuTile("Settings", "Preferensi & log", Icons.Rounded.Settings, Modifier.weight(1f)) {
                        onNavigate(Destination.SETTINGS, null, null)
                    }
                }
            }
        }

        item {
            Text("AKTIVITAS SESI TERBARU", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
        }

        if (sessions.isEmpty()) {
            item {
                MarkaliCard {
                    Text("Belum ada aktivitas tercatat.", style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            items(sessions.take(5), key = { it.id }) { s ->
                MarkaliCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${s.module} • ${s.action}", style = MaterialTheme.typography.titleSmall, color = MarkaliColors.EmeraldBright)
                        Text(s.status, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(s.detail, style = MaterialTheme.typography.bodySmall)
                    Text(Formatters.formatTime(s.timestamp), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
