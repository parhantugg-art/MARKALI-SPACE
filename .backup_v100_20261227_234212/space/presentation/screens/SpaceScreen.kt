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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.markali.space.core.Formatters
import com.markali.space.data.local.entities.ProfileEntity
import com.markali.space.domain.EnvironmentSnapshot
import com.markali.space.presentation.components.InfoLine
import com.markali.space.presentation.components.MarkaliCard
import com.markali.space.presentation.components.StatusPill
import com.markali.space.presentation.theme.MarkaliColors

@Composable
fun SpaceScreen(
    environment: EnvironmentSnapshot,
    profiles: List<ProfileEntity>,
    profileApps: List<String>,
    onRefresh: () -> Unit,
    onRequestProvision: () -> Unit,
    onRequestAdmin: () -> Unit,
    onCreateProfile: (String, String) -> Unit,
    onInspectProfile: (ProfileEntity) -> Unit,
    onDeleteProfile: (Long, String) -> Unit,
    onResetAppData: (String) -> Unit,
    onWipeWorkProfile: () -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var showWipeConfirm by remember { mutableStateOf(false) }
    var resetPkg by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(6.dp)) }

        item {
            MarkaliCard(borderColor = if (environment.isManagedProfileOwner || environment.isDeviceOwner) MarkaliColors.Emerald else MarkaliColors.Border) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ENVIRONMENT STATUS", style = MaterialTheme.typography.titleMedium, color = MarkaliColors.EmeraldBright)
                    IconButton(onClick = onRefresh) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh") }
                }
                StatusPill(environment.statusText, active = environment.isManagedProfileOwner || environment.isDeviceOwner, warn = environment.workProfileSupported)
                InfoLine("Mode Aktif", environment.activeProfileTag)
                InfoLine("Jumlah User Profile", environment.profileCount.toString())
                InfoLine("Managed Users API", if (environment.workProfileSupported) "Didukung" else "Tidak didukung")
                InfoLine("Device Admin", if (environment.isAdminActive) "Aktif" else "Nonaktif")
                Text(environment.sdkCompatibilityNote, style = MaterialTheme.typography.labelSmall)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRequestProvision,
                        enabled = environment.canCreateManagedProfile,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null)
                        Text("  Init Work Profile")
                    }
                    OutlinedButton(onClick = onRequestAdmin) {
                        Text("Device Admin")
                    }
                }
                if (!environment.canCreateManagedProfile && !environment.isManagedProfileOwner && !environment.isDeviceOwner) {
                    Text(
                        "Provisioning otomatis tidak tersedia pada ROM ini atau perangkat sudah memiliki profil kerja. Kamu tetap bisa membuat catatan profil lokal dan memantau aplikasi lintas profil di bawah.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MarkaliColors.Warning
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("DAFTAR PROFIL (${profiles.size})", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = { showCreate = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("  Create Profile")
                }
            }
        }

        if (profiles.isEmpty()) {
            item {
                MarkaliCard {
                    Text("Belum ada profil tersimpan. Tekan Create Profile untuk mencatat profil baru.", style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            items(profiles, key = { it.id }) { p ->
                MarkaliCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.profileName, style = MaterialTheme.typography.titleSmall)
                            Text("${p.profileType} • Inspeksi: ${Formatters.formatTime(p.lastInspectedAt)}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (p.isActive) StatusPill("Aktif", active = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onInspectProfile(p) }, modifier = Modifier.weight(1f)) {
                            Text("Inspect Profile")
                        }
                        IconButton(onClick = { onDeleteProfile(p.id, p.profileName) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = MarkaliColors.Danger)
                        }
                    }
                }
            }
        }

        item {
            MarkaliCard {
                Text("RESET & ERROR RECOVERY", style = MaterialTheme.typography.titleSmall, color = MarkaliColors.EmeraldBright)
                Text("clearApplicationUserData() hanya diizinkan Android bila MARKALI SPACE berstatus Profile Owner atau Device Owner.", style = MaterialTheme.typography.labelSmall)
                OutlinedTextField(
                    value = resetPkg,
                    onValueChange = { resetPkg = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Package Name target reset") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onResetAppData(resetPkg) },
                        enabled = environment.isManagedProfileOwner || environment.isDeviceOwner,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null)
                        Text("  Reset App Data")
                    }
                    OutlinedButton(onClick = onRefresh) {
                        Text("Recover")
                    }
                }
                if (environment.isManagedProfileOwner) {
                    Button(
                        onClick = { showWipeConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MarkaliColors.Danger),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                        Text("  Remove Managed Profile")
                    }
                }
            }
        }

        item {
            Text("APLIKASI DI USER PROFILES (${profileApps.size})", style = MaterialTheme.typography.labelSmall)
        }
        items(profileApps.take(25)) { entry ->
            MarkaliCard {
                Text(entry, style = MaterialTheme.typography.bodySmall)
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("MANAGED_SPACE") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Buat Profil Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Profil") }, singleLine = true)
                    OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("Tipe (MANAGED_SPACE/APP_GROUP)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onCreateProfile(name, type); showCreate = false }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Batal") }
            }
        )
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            title = { Text("Hapus Work Profile?") },
            text = { Text("Operasi wipeData(0) akan menghapus seluruh aplikasi dan data di dalam Work Profile ini secara permanen.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MarkaliColors.Danger),
                    onClick = { showWipeConfirm = false; onWipeWorkProfile() }
                ) { Text("Hapus Profil") }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) { Text("Batal") }
            }
        )
    }
}
