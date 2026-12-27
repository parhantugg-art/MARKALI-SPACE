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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.markali.space.data.local.entities.ApplicationEntity
import com.markali.space.domain.WhatsAppStatus
import com.markali.space.presentation.components.InfoLine
import com.markali.space.presentation.components.MarkaliCard
import com.markali.space.presentation.components.StatusPill
import com.markali.space.presentation.theme.MarkaliColors

@Composable
fun AppsScreen(
    subTab: Int,
    onSelectSubTab: (Int) -> Unit,
    apps: List<ApplicationEntity>,
    whatsAppStatuses: List<WhatsAppStatus>,
    showSystemApps: Boolean,
    onToggleSystem: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onLaunch: (String) -> Unit,
    onOpenDetails: (String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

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
            Tab(selected = subTab == 0, onClick = { onSelectSubTab(0) }, text = { Text("Applications (${apps.size})") })
            Tab(selected = subTab == 1, onClick = { onSelectSubTab(1) }, text = { Text("WhatsApp") })
        }

        Crossfade(targetState = subTab, label = "apps_tab") { tab ->
            if (tab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item { Spacer(Modifier.height(6.dp)) }
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Cari nama atau package name...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = onRefresh) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                                }
                            },
                            singleLine = true
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Tampilkan aplikasi sistem", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = showSystemApps, onCheckedChange = onToggleSystem)
                        }
                    }
                    items(filtered, key = { it.packageName }) { app ->
                        MarkaliCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.titleSmall)
                                    Text(app.packageName, style = MaterialTheme.typography.labelSmall)
                                }
                                StatusPill(
                                    label = if (app.isInstalled) "v${app.versionName}" else "Dihapus",
                                    active = app.isInstalled,
                                    warn = app.isSystemApp
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onLaunch(app.packageName) },
                                    enabled = app.isInstalled,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                                    Text("  Open")
                                }
                                OutlinedButton(onClick = { onOpenDetails(app.packageName) }) {
                                    Icon(Icons.Rounded.Info, contentDescription = null)
                                    Text("  Info")
                                }
                            }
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
                    items(whatsAppStatuses, key = { it.packageName }) { wa ->
                        MarkaliCard(
                            borderColor = if (wa.installedInCurrentProfile) MarkaliColors.Emerald.copy(alpha = 0.55f) else MarkaliColors.Border
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(wa.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(wa.packageName, style = MaterialTheme.typography.labelSmall)
                                }
                                StatusPill(if (wa.installedInCurrentProfile) "Terpasang" else "Belum Ada", wa.installedInCurrentProfile)
                            }
                            InfoLine("Versi", wa.versionName)
                            InfoLine(
                                "Profil Lain",
                                if (wa.availableInOtherProfiles.isEmpty()) "Tidak terdeteksi" else wa.availableInOtherProfiles.joinToString(", ")
                            )
                            if (wa.installedInCurrentProfile) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onLaunch(wa.packageName) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                                        Text("  Open Application")
                                    }
                                    OutlinedButton(onClick = { onOpenDetails(wa.packageName) }) {
                                        Text("App Info")
                                    }
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onOpenUrl(wa.officialStoreUrl) }, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.Download, contentDescription = null)
                                        Text("  Play Store")
                                    }
                                    OutlinedButton(onClick = { onOpenUrl(wa.officialWebUrl) }) {
                                        Text("Web Resmi")
                                    }
                                }
                            }
                        }
                    }
                    item {
                        MarkaliCard {
                            Text("Catatan Multi-Lingkungan Resmi", style = MaterialTheme.typography.titleSmall, color = MarkaliColors.EmeraldBright)
                            Text(
                                "MARKALI SPACE tidak memaksa instalasi ulang jika aplikasi sudah tersedia. Untuk menjalankan dua akun secara terpisah, gunakan fitur Work Profile (tab Space), dual app bawaan OEM, atau WhatsApp Linked Devices resmi.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}
