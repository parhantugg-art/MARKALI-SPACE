package com.markali.space.application

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.markali.space.domain.InstalledAppInfo

class ApplicationManager(private val context: Context) {
    private val pm: PackageManager = context.packageManager

    fun loadInstalledApps(includeSystem: Boolean): List<InstalledAppInfo> {
        val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(0)
        }
        val now = System.currentTimeMillis()
        return packages.mapNotNull { info ->
            val appInfo = info.applicationInfo ?: return@mapNotNull null
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (isSys && !includeSystem) return@mapNotNull null
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(info.packageName)
            val category = when (info.packageName) {
                "com.whatsapp", "com.whatsapp.w4b" -> "WHATSAPP"
                else -> if (isSys) "SYSTEM" else "USER"
            }
            InstalledAppInfo(
                packageName = info.packageName,
                label = label,
                versionName = info.versionName ?: "-",
                versionCode = info.longVersionCode,
                isSystemApp = isSys,
                isInstalled = true,
                profileTag = "CURRENT",
                category = category,
                lastSyncedAt = now
            )
        }.sortedBy { it.label.lowercase() }
    }

    fun getAppVersion(packageName: String): String? = runCatching {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, 0)
        }
        info.versionName ?: info.longVersionCode.toString()
    }.getOrNull()

    fun launchApp(packageName: String): Result<Unit> = runCatching {
        val intent = pm.getLaunchIntentForPackage(packageName)
            ?: error("Aplikasi $packageName tidak ditemukan atau tidak memiliki Launcher Activity.")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun openAppDetails(packageName: String): Result<Unit> = runCatching {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openUrl(url: String): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
