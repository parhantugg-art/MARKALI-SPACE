package com.markali.space.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val BgDark = Color(0xFF0B1110)
private val CardDark = Color(0xFF121C1A)
private val BorderDark = Color(0xFF1E302C)
private val AccentGreen = Color(0xFF1FD18B)
private val WarnAmber = Color(0xFFF5A623)
private val DangerRed = Color(0xFFE05252)
private val TextMuted = Color(0xFF8FA6A0)

@Composable
fun WorkCatalogScreen(
    onClose: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isWorkPO = remember { WorkApkInstaller.isWorkProfileOwner(context) }
    var catalogUrl by remember { mutableStateOf(WorkApkInstaller.loadCatalogUrl(context)) }
    var items by remember { mutableStateOf<List<CatalogApk>>(emptyList()) }
    var isLoadingCatalog by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("") }
    var statusIsError by remember { mutableStateOf(false) }
    var showWipeConfirm by remember { mutableStateOf(false) }

    val progressMap = remember { mutableStateMapOf<String, Int>() }
    val busyMap = remember { mutableStateMapOf<String, Boolean>() }
    val installedMap = remember { mutableStateMapOf<String, Boolean>() }

    fun refreshInstalledFlags(list: List<CatalogApk>) {
        list.forEach { apk ->
            installedMap[apk.packageName] = WorkApkInstaller.isAppInstalled(context, apk.packageName)
        }
    }

    fun loadCatalog(urlToLoad: String) {
        scope.launch {
            isLoadingCatalog = true
            statusText = ""
            WorkApkInstaller.fetchCatalog(urlToLoad).fold(
                onSuccess = { list ->
                    items = list
                    refreshInstalledFlags(list)
                    statusIsError = false
                    statusText = "Katalog dimuat (${list.size} aplikasi)."
                },
                onFailure = { e ->
                    statusIsError = true
                    statusText = e.message ?: "Gagal memuat catalog.json"
                }
            )
            isLoadingCatalog = false
        }
    }

    LaunchedEffect(Unit) {
        if (catalogUrl.isNotBlank()) {
            loadCatalog(catalogUrl)
        }
        InstallEventBus.events.collect { ev ->
            busyMap[ev.packageName] = false
            progressMap.remove(ev.packageName)
            statusIsError = !ev.ok
            statusText = ev.message
            if (ev.ok) {
                installedMap[ev.packageName] = WorkApkInstaller.isAppInstalled(context, ev.packageName)
            }
        }
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            containerColor = CardDark,
            title = {
                Text("Hapus Work Profile?", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Hanya Work Profile beserta seluruh data di dalamnya yang akan dihapus. " +
                        "Profil Personal (Utama) tetap aman dan tidak di-reset.",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWipeConfirm = false
                        WorkApkInstaller.wipeWorkProfileOnly(context).onFailure { e ->
                            statusIsError = true
                            statusText = e.message ?: "Gagal menghapus Work Profile"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Ya, Hapus Work", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) {
                    Text("Batal", color = TextMuted)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "KATALOG APK (TANPA GMAIL)",
                    color = AccentGreen,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isWorkPO) {
                        "Mode: Profile Owner (Work Profile aktif)"
                    } else {
                        "Mode: Non-PO (izin install manual mungkin muncul)"
                    },
                    color = if (isWorkPO) AccentGreen else WarnAmber,
                    fontSize = 12.sp
                )
            }
            if (onClose != null) {
                TextButton(onClick = onClose) {
                    Text("Tutup", color = TextMuted)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(1.dp, BorderDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                OutlinedTextField(
                    value = catalogUrl,
                    onValueChange = { catalogUrl = it },
                    label = { Text("URL catalog.json", color = TextMuted, fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGreen,
                        unfocusedBorderColor = BorderDark,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            WorkApkInstaller.saveCatalogUrl(context, catalogUrl)
                            loadCatalog(catalogUrl)
                        },
                        enabled = !isLoadingCatalog,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isLoadingCatalog) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = BgDark
                            )
                        } else {
                            Text("Simpan & Muat", color = BgDark, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (isWorkPO) {
                        OutlinedButton(
                            onClick = { showWipeConfirm = true },
                            border = BorderStroke(1.dp, DangerRed)
                        ) {
                            Text("Hapus Work", color = DangerRed)
                        }
                    }
                }
                if (!isWorkPO && !WorkApkInstaller.canRequestUnknownInstalls(context)) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { WorkApkInstaller.openUnknownSourcesSettings(context) },
                        border = BorderStroke(1.dp, WarnAmber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Aktifkan Izin Install Unknown Apps",
                            color = WarnAmber,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        if (statusText.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = statusText,
                color = if (statusIsError) DangerRed else AccentGreen,
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items, key = { it.id }) { apk ->
                val isBusy = busyMap[apk.packageName] == true
                val progress = progressMap[apk.packageName]
                val installed = installedMap[apk.packageName] == true

                Card(
                    colors = CardDefaults.cardColors(containerColor = CardDark),
                    border = BorderStroke(1.dp, BorderDark),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = apk.name,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = buildString {
                                        append(apk.packageName)
                                        if (apk.version.isNotBlank()) append(" • v${apk.version}")
                                    },
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = if (installed) "Terpasang" else "Belum",
                                color = if (installed) AccentGreen else TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (isBusy) {
                            Spacer(Modifier.height(8.dp))
                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = AccentGreen,
                                    trackColor = BorderDark
                                )
                                Text(
                                    text = "Mengunduh $progress%...",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = AccentGreen,
                                    trackColor = BorderDark
                                )
                                Text(
                                    text = "Memproses instalasi...",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (!isWorkPO && !WorkApkInstaller.canRequestUnknownInstalls(context)) {
                                        WorkApkInstaller.openUnknownSourcesSettings(context)
                                        return@Button
                                    }
                                    scope.launch {
                                        busyMap[apk.packageName] = true
                                        progressMap.remove(apk.packageName)
                                        val res = WorkApkInstaller.downloadAndInstall(
                                            context = context,
                                            item = apk,
                                            onProgress = { pct -> progressMap[apk.packageName] = pct }
                                        )
                                        res.onFailure { e ->
                                            busyMap[apk.packageName] = false
                                            progressMap.remove(apk.packageName)
                                            statusIsError = true
                                            statusText = e.message ?: "Gagal unduh ${apk.name}"
                                        }
                                    }
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = AccentGreen),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (installed) "Update" else "Unduh & Pasang",
                                    color = BgDark,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            if (installed) {
                                OutlinedButton(
                                    onClick = { WorkApkInstaller.launchApp(context, apk.packageName) },
                                    border = BorderStroke(1.dp, AccentGreen)
                                ) {
                                    Text("Buka", color = AccentGreen, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
