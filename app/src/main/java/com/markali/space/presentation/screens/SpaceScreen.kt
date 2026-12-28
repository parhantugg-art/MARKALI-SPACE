package com.markali.space.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.markali.space.core.Formatters
import com.markali.space.data.local.entities.ProfileEntity
import com.markali.space.domain.EnvironmentSnapshot
import com.markali.space.domain.ProfileAppEntry
import com.markali.space.environment.EnvironmentManager
import com.markali.space.presentation.components.InfoLine
import com.markali.space.presentation.components.MarkaliCard
import com.markali.space.presentation.components.StatusPill
import com.markali.space.presentation.theme.MarkaliColors
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import com.markali.space.catalog.WorkCatalogActivity

private data class CloneCandidate(val label: String, val packageName: String, val defaultChecked: Boolean)

private val DEFAULT_CLONE_CANDIDATES = listOf(
    CloneCandidate("WhatsApp", "com.whatsapp", true),
    CloneCandidate("WhatsApp Business", "com.whatsapp.w4b", true),
    CloneCandidate("Telegram", "org.telegram.messenger", false),
    CloneCandidate("Chrome", "com.android.chrome", false),
    CloneCandidate("MARKALI SPACE", "com.markali.space", false)
)

@Composable
fun SpaceScreen(
    environment: EnvironmentSnapshot,
    profiles: List<ProfileEntity>,
    profileAppEntries: List<ProfileAppEntry>,
    onRefresh: () -> Unit,
    onRequestProvision: () -> Unit,
    onRequestAdmin: () -> Unit,
    onCreateProfile: (String, String) -> Unit,
    onCreateNativeUser: (String, Boolean, Boolean) -> Unit,
    onSwitchUser: (Long) -> Unit,
    onRemoveUser: (Long) -> Unit,
    onLaunchProfileApp: (ProfileAppEntry) -> Unit,
    onLaunchPackageInProfile: (Long, String) -> Unit,
    onOpenUserSettings: () -> Unit,
    onOpenDevSettings: () -> Unit,
    onOpenAccountsSettings: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onShareText: (String) -> Unit,
    onInspectProfile: (ProfileEntity) -> Unit,
    onDeleteProfile: (Long, String) -> Unit,
    onResetAppData: (String) -> Unit,
    onSetAppHidden: (String, Boolean) -> Unit,
    onWipeWorkProfile: () -> Unit
) {
    val context = LocalContext.current

    var showCreateLocal by remember { mutableStateOf(false) }
    var showNewUserWizard by remember { mutableStateOf(false) }
    var showWipeConfirm by remember { mutableStateOf(false) }
    var pendingRemoveUserSerial by remember { mutableStateOf<Long?>(null) }
    var resetPkg by remember { mutableStateOf("") }
    var appQuery by remember { mutableStateOf("") }
    var selectedProfileSerial by remember { mutableStateOf<Long?>(null) }

    val isPrivileged = environment.isManagedProfileOwner || environment.isDeviceOwner

    val filteredApps = remember(profileAppEntries, appQuery, selectedProfileSerial) {
        val q = appQuery.trim().lowercase()
        profileAppEntries.filter { entry ->
            val matchProfile = selectedProfileSerial == null || entry.userSerial == selectedProfileSerial
            val matchQuery = q.isEmpty() ||
                entry.label.lowercase().contains(q) ||
                entry.packageName.lowercase().contains(q) ||
                entry.userLabel.lowercase().contains(q)
            matchProfile && matchQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(6.dp)) }

        item {
            MarkaliCard(borderColor = if (isPrivileged) MarkaliColors.Emerald else MarkaliColors.Border) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ENVIRONMENT STATUS", style = MaterialTheme.typography.titleMedium, color = MarkaliColors.EmeraldBright)
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = MarkaliColors.EmeraldBright)
                    }
                }
                StatusPill(
                    label = environment.statusText,
                    active = isPrivileged,
                    warn = environment.workProfileSupported || environment.supportsMultipleUsers
                )
                InfoLine("Mode Aktif", environment.activeProfileTag)
                InfoLine("Total Profil Sistem", environment.profileCount.toString())
                InfoLine("Multi-User Android", if (environment.supportsMultipleUsers) "Didukung" else "Dibatasi ROM")
                InfoLine("Managed Users API", if (environment.workProfileSupported) "Didukung" else "Tidak didukung")
                InfoLine("Device Admin", if (environment.isAdminActive) "Aktif" else "Nonaktif")
                Text(environment.sdkCompatibilityNote, style = MaterialTheme.typography.labelSmall)

                if (environment.isDeviceOwner) {
                    Button(
                        onClick = { showNewUserWizard = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                        Text("  Buat User Android Baru (Native)")
                    }
                } else if (environment.canCreateManagedProfile) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRequestProvision, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Security, contentDescription = null)
                            Text("  Init Work Profile")
                        }
                        OutlinedButton(onClick = onRequestAdmin) {
                            Text("Admin")
                        }
                    }
                } else if (environment.hasOtherExistingProfile) {
                    Surface(
                        color = MarkaliColors.Warning.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MarkaliColors.Warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Terdeteksi ${environment.profileCount} profil (kemungkinan Work Profile Island / Dual Apps). Android membatasi 1 Work Profile per HP. Untuk membuat User baru tanpa menghapus Island, pakai Wizard User Baru (ADB/Termux) di bawah.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MarkaliColors.Warning,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRequestProvision, modifier = Modifier.weight(1f)) {
                            Text("Coba Provision")
                        }
                        OutlinedButton(onClick = onRequestAdmin) {
                            Text("Device Admin")
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRequestProvision, enabled = false, modifier = Modifier.weight(1f)) {
                            Text("Work Profile Terbatas")
                        }
                        OutlinedButton(onClick = onRequestAdmin) {
                            Text("Device Admin")
                        }
                    }
                }
            }
        }

        // ---- v1.0.1 NEW USER / PROFILE CREATOR ----
        item {
            MarkaliCard(borderColor = MarkaliColors.Emerald.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = MarkaliColors.EmeraldBright)
                        Text("BUAT USER / PROFIL BARU", style = MaterialTheme.typography.titleSmall, color = MarkaliColors.EmeraldBright)
                    }
                    StatusPill(
                        label = if (environment.isDeviceOwner) "Native" else "ADB/Termux",
                        active = environment.isDeviceOwner,
                        warn = !environment.isDeviceOwner
                    )
                }
                Text(
                    text = if (environment.isDeviceOwner) {
                        "Hak Device Owner aktif — kamu bisa membuat, berpindah, dan menghapus User Android baru langsung dari sini."
                    } else {
                        "Buat User Android baru terpisah (bisa punya WhatsApp, akun Google, dan penyimpanan sendiri) lewat Wizard perintah Termux/ADB tanpa root, atau lewat menu Multi-User sistem."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showNewUserWizard = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null)
                        Text("  Buat User Baru")
                    }
                    OutlinedButton(onClick = { showCreateLocal = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Text("  Catatan")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onOpenUserSettings) {
                        Icon(Icons.Rounded.Group, contentDescription = null)
                        Text("  Multi-User")
                    }
                    OutlinedButton(onClick = onOpenDevSettings) {
                        Text("Wireless Debug")
                    }
                    OutlinedButton(onClick = onOpenAccountsSettings) {
                        Text("Akun & Work")
                    }
                }
                    Button(
                        onClick = {
                            context.startActivity(Intent(context, WorkCatalogActivity::class.java))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Text(" Katalog APK (Tanpa Gmail)")
                    }
            }
        }

        // ---- REAL DETECTED SYSTEM PROFILES ----
        item {
            Text("PROFIL SISTEM TERDETEKSI (${environment.profiles.size})", style = MaterialTheme.typography.labelSmall)
        }
        items(environment.profiles, key = { it.serialNumber }) { p ->
            MarkaliCard(borderColor = if (p.isCurrentProfile) MarkaliColors.Emerald.copy(alpha = 0.45f) else MarkaliColors.Border) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.label, style = MaterialTheme.typography.titleSmall)
                        Text("Serial #${p.serialNumber} • ${p.appCount} aplikasi", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (p.isQuietMode) StatusPill("Pause", active = false, warn = true)
                        StatusPill(if (p.isCurrentProfile) "Aktif" else if (p.isRunning) "Jalan" else "Siap", active = p.isCurrentProfile || p.isRunning)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (p.hasWhatsApp) {
                        OutlinedButton(onClick = { onLaunchPackageInProfile(p.serialNumber, "com.whatsapp") }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                            Text("  WhatsApp")
                        }
                    }
                    if (p.hasWhatsAppBusiness) {
                        OutlinedButton(onClick = { onLaunchPackageInProfile(p.serialNumber, "com.whatsapp.w4b") }) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                            Text("  WA Biz")
                        }
                    }
                    if (environment.isDeviceOwner && p.isSecondaryManagedByDo) {
                        Button(onClick = { onSwitchUser(p.serialNumber) }) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                            Text("  Pindah")
                        }
                        OutlinedButton(
                            onClick = { pendingRemoveUserSerial = p.serialNumber },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MarkaliColors.Danger)
                        ) {
                            Text("Hapus")
                        }
                    }
                }
            }
        }

        // ---- SAVED LOCAL PROFILE NOTES ----
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("CATATAN PROFIL LOKAL (${profiles.size})", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = { showCreateLocal = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("  Tambah")
                }
            }
        }

        if (profiles.isEmpty()) {
            item {
                MarkaliCard {
                    Text(
                        "Belum ada catatan profil tersimpan. Gunakan tombol \"Buat User Baru\" untuk User Android asli, atau \"Catatan\" untuk label ruang kerja lokal.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            items(profiles, key = { it.id }) { p ->
                MarkaliCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.profileName, style = MaterialTheme.typography.titleSmall)
                            Text("${p.profileType} • Inspeksi: ${Formatters.formatTime(p.lastInspectedAt)}", style = MaterialTheme.typography.labelSmall)
                        }
                        if (p.isActive) StatusPill("Aktif", active = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onInspectProfile(p) }, modifier = Modifier.weight(1f)) {
                            Text("Inspect")
                        }
                        IconButton(onClick = { onDeleteProfile(p.id, p.profileName) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = MarkaliColors.Danger)
                        }
                    }
                }
            }
        }

        // ---- PRIVILEGED RESET / HIDE TOOLS ----
        item {
            MarkaliCard {
                Text("RESET & KONTROL APLIKASI", style = MaterialTheme.typography.titleSmall, color = MarkaliColors.EmeraldBright)
                Text(
                    "clearApplicationUserData() & hide/unhide aplikasi hanya diizinkan Android bila MARKALI SPACE berstatus Profile Owner atau Device Owner.",
                    style = MaterialTheme.typography.labelSmall
                )
                OutlinedTextField(
                    value = resetPkg,
                    onValueChange = { resetPkg = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Package Name (cth: com.whatsapp)") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onResetAppData(resetPkg) },
                        enabled = isPrivileged,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null)
                        Text("  Reset Data")
                    }
                    OutlinedButton(onClick = onRefresh) {
                        Text("Recover")
                    }
                }
                if (isPrivileged) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onSetAppHidden(resetPkg, true) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null)
                            Text("  Sembunyikan")
                        }
                        OutlinedButton(onClick = { onSetAppHidden(resetPkg, false) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null)
                            Text("  Tampilkan")
                        }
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

        // ---- CROSS-PROFILE APP LAUNCHER ----
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PELUNCUR APLIKASI LINTAS PROFIL (${filteredApps.size})", style = MaterialTheme.typography.labelSmall)
                OutlinedTextField(
                    value = appQuery,
                    onValueChange = { appQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Cari aplikasi di semua profil...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true
                )
                if (environment.profiles.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedProfileSerial == null,
                            onClick = { selectedProfileSerial = null },
                            label = { Text("Semua") }
                        )
                        environment.profiles.forEach { p ->
                            FilterChip(
                                selected = selectedProfileSerial == p.serialNumber,
                                onClick = { selectedProfileSerial = p.serialNumber },
                                label = { Text(if (p.isCurrentProfile) "Personal" else "Profil #${p.serialNumber}") }
                            )
                        }
                    }
                }
            }
        }
        items(
            filteredApps.take(if (appQuery.isBlank()) 35 else 80),
            key = { "${it.userSerial}:${it.packageName}:${it.activityClassName}" }
        ) { entry ->
            MarkaliCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.label, style = MaterialTheme.typography.titleSmall)
                        Text("${entry.userLabel} • ${entry.packageName}", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = { onLaunchProfileApp(entry) }) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                        Text("  Open")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showNewUserWizard) {
        CreateNewUserWizardDialog(
            isDeviceOwner = environment.isDeviceOwner,
            onDismiss = { showNewUserWizard = false },
            onCreateNative = { name, skipSetup, leaveSys ->
                onCreateNativeUser(name, skipSetup, leaveSys)
                showNewUserWizard = false
            },
            onCopy = onCopyText,
            onShare = onShareText,
            onOpenDevSettings = onOpenDevSettings
        )
    }

    if (showCreateLocal) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("WORKSPACE_TAG") }
        AlertDialog(
            onDismissRequest = { showCreateLocal = false },
            title = { Text("Tambah Catatan Profil Lokal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Ini hanya menyimpan label di database lokal (tidak membuat user OS baru).",
                        style = MaterialTheme.typography.labelSmall
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Profil") }, singleLine = true)
                    OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("Tipe (WORKSPACE_TAG/WA_SLOT)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onCreateProfile(name, type); showCreateLocal = false }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateLocal = false }) { Text("Batal") }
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

    pendingRemoveUserSerial?.let { serial ->
        AlertDialog(
            onDismissRequest = { pendingRemoveUserSerial = null },
            title = { Text("Hapus User #$serial?") },
            text = { Text("User sekunder #$serial beserta seluruh aplikasi dan datanya akan dihapus permanen oleh Device Owner.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MarkaliColors.Danger),
                    onClick = {
                        pendingRemoveUserSerial = null
                        onRemoveUser(serial)
                    }
                ) { Text("Hapus User") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoveUserSerial = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun CreateNewUserWizardDialog(
    isDeviceOwner: Boolean,
    onDismiss: () -> Unit,
    onCreateNative: (String, Boolean, Boolean) -> Unit,
    onCopy: (String, String) -> Unit,
    onShare: (String) -> Unit,
    onOpenDevSettings: () -> Unit
) {
    var userName by remember { mutableStateOf("MARKALI-2") }
    var targetUserId by remember { mutableStateOf("12") }
    var mode by remember {
        mutableStateOf(
            if (isDeviceOwner) "NATIVE" else EnvironmentManager.MODE_SECONDARY_USER
        )
    }
    var skipSetup by remember { mutableStateOf(true) }
    var leaveSystemApps by remember { mutableStateOf(true) }
    var selectedPkgs by remember {
        mutableStateOf(DEFAULT_CLONE_CANDIDATES.filter { it.defaultChecked }.map { it.packageName }.toSet())
    }

    val plan = remember(userName, mode, selectedPkgs, targetUserId) {
        val adbMode = if (mode == "NATIVE") EnvironmentManager.MODE_SECONDARY_USER else mode
        EnvironmentManager.buildAdbUserCommandPlan(
            rawName = userName,
            mode = adbMode,
            packages = selectedPkgs.toList(),
            targetUserId = targetUserId
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat User Android Baru") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isDeviceOwner) {
                        FilterChip(
                            selected = mode == "NATIVE",
                            onClick = { mode = "NATIVE" },
                            label = { Text("Native (DO)") }
                        )
                    }
                    FilterChip(
                        selected = mode == EnvironmentManager.MODE_SECONDARY_USER,
                        onClick = { mode = EnvironmentManager.MODE_SECONDARY_USER },
                        label = { Text("User Baru") }
                    )
                    FilterChip(
                        selected = mode == EnvironmentManager.MODE_MANAGED_PROFILE,
                        onClick = { mode = EnvironmentManager.MODE_MANAGED_PROFILE },
                        label = { Text("Work Profile") }
                    )
                    FilterChip(
                        selected = mode == EnvironmentManager.MODE_DEVICE_OWNER,
                        onClick = { mode = EnvironmentManager.MODE_DEVICE_OWNER },
                        label = { Text("Device Owner") }
                    )
                }

                OutlinedTextField(
                    value = userName,
                    onValueChange = { userName = it },
                    label = { Text("Nama User / Profil Baru") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (mode == "NATIVE") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Lewati Setup Wizard", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = skipSetup, onCheckedChange = { skipSetup = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Biarkan app sistem aktif", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = leaveSystemApps, onCheckedChange = { leaveSystemApps = it })
                    }
                    Text(
                        "Tekan Buat Sekarang untuk memanggil DevicePolicyManager.createAndManageUser() secara langsung.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MarkaliColors.EmeraldBright
                    )
                } else {
                    if (mode != EnvironmentManager.MODE_DEVICE_OWNER) {
                        Text("Aplikasi otomatis ikut terpasang:", style = MaterialTheme.typography.labelSmall)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            DEFAULT_CLONE_CANDIDATES.forEach { cand ->
                                val checked = selectedPkgs.contains(cand.packageName)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedPkgs = if (isChecked) selectedPkgs + cand.packageName else selectedPkgs - cand.packageName
                                        }
                                    )
                                    Text("${cand.label} (${cand.packageName})", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = targetUserId,
                            onValueChange = { targetUserId = it.filter { ch -> ch.isDigit() } },
                            label = { Text("User ID kelola manual (opsional, cth: 12)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text(plan.note, style = MaterialTheme.typography.labelSmall, color = MarkaliColors.Warning)

                    Text("Perintah Termux / ADB:", style = MaterialTheme.typography.labelSmall)
                    Surface(
                        color = MarkaliColors.Bg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MarkaliColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = plan.mainActionCmd,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = MarkaliColors.EmeraldBright,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(onClick = { onCopy("Script Lengkap", plan.fullScript) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                            Text("  Full Script")
                        }
                        OutlinedButton(onClick = { onCopy("Cek Kapasitas", plan.checkCapacityCmd) }) {
                            Text("Cek max_users")
                        }
                        OutlinedButton(onClick = { onCopy("Perintah Kelola", plan.manageCmd) }) {
                            Text("Kelola/Hapus")
                        }
                        OutlinedButton(onClick = { onShare(plan.fullScript) }) {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                            Text("  Bagikan")
                        }
                    }

                    TextButton(onClick = onOpenDevSettings) {
                        Text("Buka Developer Options / Wireless Debugging")
                    }
                }
            }
        },
        confirmButton = {
            if (mode == "NATIVE") {
                Button(onClick = { onCreateNative(userName, skipSetup, leaveSystemApps) }) {
                    Text("Buat Sekarang")
                }
            } else {
                Button(onClick = { onCopy("Perintah Buat User", plan.mainActionCmd) }) {
                    Text("Salin Perintah")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
