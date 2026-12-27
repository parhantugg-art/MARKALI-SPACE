package com.markali.space.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.markali.space.core.Formatters
import com.markali.space.domain.DeviceInfoSnapshot
import com.markali.space.presentation.components.InfoLine
import com.markali.space.presentation.components.MarkaliCard
import com.markali.space.presentation.theme.MarkaliColors

@Composable
fun SettingsScreen(
    device: DeviceInfoSnapshot,
    autoReconnect: Boolean,
    showSystemApps: Boolean,
    defaultDns: String,
    sessionCount: Int,
    onRefresh: () -> Unit,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onToggleSystemApps: (Boolean) -> Unit,
    onSaveDns: (String) -> Unit,
    onClearSessions: () -> Unit
) {
    var dnsInput by remember(defaultDns) { mutableStateOf(defaultDns) }
    val storageUsedRatio = if (device.totalStorageBytes > 0) {
        1f - (device.availableStorageBytes.toFloat() / device.totalStorageBytes.toFloat())
    } else 0f
    val ramUsedRatio = if (device.totalRamBytes > 0) {
        1f - (device.availableRamBytes.toFloat() / device.totalRamBytes.toFloat())
    } else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(6.dp)) }

        item {
            MarkaliCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("DEVICE INFORMATION", style = MaterialTheme.typography.titleMedium, color = MarkaliColors.EmeraldBright)
                    IconButton(onClick = onRefresh) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh") }
                }
                InfoLine("Manufacturer", device.manufacturer)
                InfoLine("Device Model", device.model)
                InfoLine("Android Version", device.androidVersion)
                InfoLine("SDK Version", device.sdkInt.toString())
                InfoLine("App Version", "v${device.appVersionName} (${device.appVersionCode})")
                InfoLine("Environment", device.environmentSummary)
            }
        }

        item {
            MarkaliCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = MarkaliColors.EmeraldBright)
                    Text("STORAGE MANAGEMENT", style = MaterialTheme.typography.titleSmall)
                }
                InfoLine("Tersedia", "${Formatters.formatBytes(device.availableStorageBytes)} /${Formatters.formatBytes(device.totalStorageBytes)}")
                LinearProgressIndicator(
                    progress = { storageUsedRatio.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = MarkaliColors.EmeraldBright,
                    trackColor = MarkaliColors.SurfaceAlt
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = MarkaliColors.EmeraldBright)
                    Text("MEMORY (RAM)", style = MaterialTheme.typography.titleSmall)
                }
                InfoLine("Tersedia", "${Formatters.formatBytes(device.availableRamBytes)} /${Formatters.formatBytes(device.totalRamBytes)}")
                LinearProgressIndicator(
                    progress = { ramUsedRatio.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (device.lowMemory) MarkaliColors.Warning else MarkaliColors.Emerald,
                    trackColor = MarkaliColors.SurfaceAlt
                )
            }
        }

        item {
            MarkaliCard {
                Text("CONFIGURATION", style = MaterialTheme.typography.titleSmall, color = MarkaliColors.EmeraldBright)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("VPN Auto-Reconnect", style = MaterialTheme.typography.bodyMedium)
                        Text("Coba sambung ulang otomatis jika tunnel terputus", style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(checked = autoReconnect, onCheckedChange = onToggleAutoReconnect)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tampilkan Aplikasi Sistem", style = MaterialTheme.typography.bodyMedium)
                        Text("Sertakan paket sistem Android di tab Apps", style = MaterialTheme.typography.labelSmall)
                    }
                    Switch(checked = showSystemApps, onCheckedChange = onToggleSystemApps)
                }
                OutlinedTextField(
                    value = dnsInput,
                    onValueChange = { dnsInput = it },
                    label = { Text("DNS IPv4 Default") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Button(onClick = { onSaveDns(dnsInput) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Save, contentDescription = null)
                    Text("  Simpan DNS Default")
                }
            }
        }

        item {
            MarkaliCard {
                Text("SESSION & SECURITY", style = MaterialTheme.typography.titleSmall, color = MarkaliColors.EmeraldBright)
                Text("Kredensial Proxy & konfigurasi VPN dienkripsi dengan Android Keystore (AES-256-GCM). Tidak membutuhkan login Google.", style = MaterialTheme.typography.labelSmall)
                InfoLine("Total Log Sesi", "$sessionCount entri")
                OutlinedButton(onClick = onClearSessions, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, tint = MarkaliColors.Danger)
                    Text("  Bersihkan Riwayat Sesi")
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
