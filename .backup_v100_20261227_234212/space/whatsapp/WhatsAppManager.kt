package com.markali.space.whatsapp

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserManager
import com.markali.space.application.ApplicationManager
import com.markali.space.domain.WhatsAppStatus

class WhatsAppManager(
    private val context: Context,
    private val appManager: ApplicationManager
) {
    companion object {
        const val PKG_MESSENGER = "com.whatsapp"
        const val PKG_BUSINESS = "com.whatsapp.w4b"
    }

    fun getStatuses(): List<WhatsAppStatus> = listOf(
        inspect(
            pkg = PKG_MESSENGER,
            title = "WhatsApp Messenger",
            playUrl = "https://play.google.com/store/apps/details?id=$PKG_MESSENGER",
            webUrl = "https://www.whatsapp.com/download"
        ),
        inspect(
            pkg = PKG_BUSINESS,
            title = "WhatsApp Business",
            playUrl = "https://play.google.com/store/apps/details?id=$PKG_BUSINESS",
            webUrl = "https://www.whatsapp.com/business"
        )
    )

    private fun inspect(pkg: String, title: String, playUrl: String, webUrl: String): WhatsAppStatus {
        val version = appManager.getAppVersion(pkg)
        val otherProfiles = detectInOtherProfiles(pkg)
        return WhatsAppStatus(
            packageName = pkg,
            displayName = title,
            installedInCurrentProfile = version != null,
            versionName = version ?: "Belum terpasang",
            availableInOtherProfiles = otherProfiles,
            officialStoreUrl = playUrl,
            officialWebUrl = webUrl
        )
    }

    private fun detectInOtherProfiles(pkg: String): List<String> {
        val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val current = Process.myUserHandle()
        val found = mutableListOf<String>()
        for (handle in userManager.userProfiles) {
            if (handle == current) continue
            val list = runCatching { launcherApps.getActivityList(pkg, handle) }.getOrDefault(emptyList())
            if (list.isNotEmpty()) {
                found.add("Profil #${handle.hashCode()}")
            }
        }
        return found
    }

    fun launch(pkg: String): Result<Unit> = appManager.launchApp(pkg)

    fun openOfficialInstall(url: String): Result<Unit> = appManager.openUrl(url)
}
