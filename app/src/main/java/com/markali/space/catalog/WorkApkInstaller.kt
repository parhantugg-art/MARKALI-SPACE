package com.markali.space.catalog

import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class CatalogApk(
    val id: String,
    val name: String,
    val packageName: String,
    val version: String,
    val apkUrl: String,
    val sha256: String = ""
)

data class InstallEvent(
    val packageName: String,
    val ok: Boolean,
    val message: String
)

object InstallEventBus {
    private val _events = MutableSharedFlow<InstallEvent>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    fun emit(event: InstallEvent) {
        _events.tryEmit(event)
    }
}

class InstallStatusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(
            PackageInstaller.EXTRA_STATUS,
            PackageInstaller.STATUS_FAILURE
        )
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        val pkg = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)
            ?: intent.getStringExtra("target_pkg").orEmpty()

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirm?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(it)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                InstallEventBus.emit(InstallEvent(pkg, true, "Terpasang: $pkg"))
            }
            else -> {
                val detail = msg.ifBlank { "kode $status" }
                InstallEventBus.emit(InstallEvent(pkg, false, "Gagal pasang $pkg ($detail)"))
            }
        }
    }
}

object WorkApkInstaller {
    private const val PREFS_NAME = "markali_catalog_prefs"
    private const val KEY_CATALOG_URL = "catalog_url"
    const val DEFAULT_CATALOG_URL = ""

    fun loadCatalogUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_CATALOG_URL, DEFAULT_CATALOG_URL).orEmpty()
    }

    fun saveCatalogUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CATALOG_URL, url.trim())
            .apply()
    }

    fun isWorkProfileOwner(context: Context): Boolean {
        val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return false
        return dpm.isProfileOwnerApp(context.packageName) &&
            !dpm.isDeviceOwnerApp(context.packageName)
    }

    /** Aman: hanya menghapus Work Profile jika aplikasi berstatus Profile Owner (bukan Device Owner). */
    fun wipeWorkProfileOnly(context: Context): Result<Unit> {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
            ?: return Result.failure(IllegalStateException("DevicePolicyManager tidak tersedia"))
        if (!isWorkProfileOwner(context)) {
            return Result.failure(
                SecurityException("Ditolak: bukan Profile Owner Work Profile.")
            )
        }
        return try {
            @Suppress("DEPRECATION")
            dpm.wipeData(0)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isAppInstalled(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    fun canRequestUnknownInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    private fun openWithRedirects(startUrl: String, maxHops: Int = 6): HttpURLConnection {
        var current = startUrl.trim()
        repeat(maxHops) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "MARKALI-SPACE/1.0.2")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val next = conn.getHeaderField("Location")
                conn.disconnect()
                if (next.isNullOrBlank()) error("Redirect tanpa header Location")
                current = URL(URL(current), next).toString()
            } else {
                if (code !in 200..299) {
                    conn.disconnect()
                    error("HTTP $code dari $current")
                }
                return conn
            }
        }
        error("Terlalu banyak redirect: $startUrl")
    }

    suspend fun fetchCatalog(catalogUrl: String): Result<List<CatalogApk>> =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                if (catalogUrl.isBlank()) {
                    error("URL catalog.json belum diisi.")
                }
                conn = openWithRedirects(catalogUrl)
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                val items = List(arr.length()) { i ->
                    val o = arr.getJSONObject(i)
                    CatalogApk(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        packageName = o.getString("packageName"),
                        version = o.optString("version", ""),
                        apkUrl = o.getString("apkUrl"),
                        sha256 = o.optString("sha256", "")
                    )
                }
                Result.success(items)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }

    suspend fun downloadAndInstall(
        context: Context,
        item: CatalogApk,
        onProgress: (Int) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val safeId = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "app" }
        val tmpApk = File(context.cacheDir, "dl_$safeId.apk")
        var conn: HttpURLConnection? = null
        try {
            conn = openWithRedirects(item.apkUrl)
            val total = conn.contentLengthLong
            var lastPct = -1
            conn.inputStream.use { input ->
                FileOutputStream(tmpApk).use { out ->
                    val buf = ByteArray(16 * 1024)
                    var copied = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        copied += n
                        if (total > 0) {
                            val pct = ((copied * 100) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                withContext(Dispatchers.Main) { onProgress(pct) }
                            }
                        }
                    }
                }
            }
            conn.disconnect()
            conn = null

            // Pastikan file adalah APK/ZIP valid (header 'PK'), bukan halaman HTML error
            val magic = ByteArray(2)
            val magicRead = FileInputStream(tmpApk).use { it.read(magic) }
            if (magicRead < 2 || magic[0] != 0x50.toByte() || magic[1] != 0x4B.toByte()) {
                error("File bukan APK valid. Pastikan URL mengarah langsung ke file .apk.")
            }

            // Validasi SHA-256 jika diisi di catalog.json
            if (item.sha256.isNotBlank()) {
                val md = MessageDigest.getInstance("SHA-256")
                FileInputStream(tmpApk).use { fis ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = fis.read(buf)
                        if (n <= 0) break
                        md.update(buf, 0, n)
                    }
                }
                val hex = md.digest().joinToString("") { "%02x".format(it) }
                if (!hex.equals(item.sha256.trim(), ignoreCase = true)) {
                    error("SHA-256 tidak cocok dengan catalog.json.")
                }
            }

            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                if (item.packageName.isNotBlank()) {
                    setAppPackageName(item.packageName)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }

            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                FileInputStream(tmpApk).use { input ->
                    session.openWrite("$safeId.apk", 0, tmpApk.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val callbackIntent = Intent(context, InstallStatusReceiver::class.java).apply {
                    putExtra("target_pkg", item.packageName)
                }
                val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pi = PendingIntent.getBroadcast(context, sessionId, callbackIntent, piFlags)
                session.commit(pi.intentSender)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
            tmpApk.delete()
        }
    }
}
