package com.markali.space.environment

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.UserManager
import androidx.core.content.ContextCompat
import com.markali.space.domain.EnvironmentSnapshot
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class EnvironmentManager(private val context: Context) {
    private val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val admin = MarkaliDeviceAdminReceiver.componentName(context)

    fun inspect(): EnvironmentSnapshot {
        val isPo = dpm.isProfileOwnerApp(context.packageName)
        val isDo = dpm.isDeviceOwnerApp(context.packageName)
        val isAdmin = dpm.isAdminActive(admin)
        val profiles = runCatching { userManager.userProfiles }.getOrDefault(emptyList())
        val supported = context.packageManager.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
        val canProvision = supported && !isPo && !isDo && createProvisionIntent().resolveActivity(context.packageManager) != null
        val managedPkgs = if (isPo || isDo) {
            runCatching {
                launcherApps.getActivityList(null, Process.myUserHandle())
                    .map { it.applicationInfo.packageName }
                    .distinct()
                    .sorted()
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val sdkNote = when {
            Build.VERSION.SDK_INT >= 36 -> "Android 16 (API ${Build.VERSION.SDK_INT}) - mode kompatibilitas"
            Build.VERSION.SDK_INT >= 34 -> "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) - FGS specialUse aktif"
            Build.VERSION.SDK_INT >= 31 -> "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) - GET_PROVISIONING_MODE aktif"
            else -> "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) - Legacy provisioning aktif"
        }

        val status = when {
            isDo -> "Device Owner Aktif"
            isPo -> "Managed Profile Aktif (Profile Owner)"
            profiles.size > 1 -> "Profil Kerja Sistem Terdeteksi (${profiles.size} profil)"
            supported -> "Didukung • Belum Diprovisi"
            else -> "Perangkat Tidak Mendukung Managed Profile"
        }

        return EnvironmentSnapshot(
            isManagedProfileOwner = isPo,
            isDeviceOwner = isDo,
            isAdminActive = isAdmin,
            profileCount = profiles.size,
            activeProfileTag = when {
                isDo -> "DEVICE_OWNER"
                isPo -> "WORK_PROFILE"
                else -> "PERSONAL"
            },
            workProfileSupported = supported,
            canCreateManagedProfile = canProvision,
            sdkCompatibilityNote = sdkNote,
            managedPackages = managedPkgs,
            statusText = status
        )
    }

    fun listProfileApps(): List<String> {
        val current = Process.myUserHandle()
        return runCatching {
            userManager.userProfiles.flatMap { handle ->
                val tag = if (handle == current) "PERSONAL" else "PROFILE#${handle.hashCode()}"
                launcherApps.getActivityList(null, handle).map {
                    "$tag: ${it.label} (${it.applicationInfo.packageName})"
                }
            }.distinct().sorted()
        }.getOrDefault(emptyList())
    }

    fun createProvisionIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, admin)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                putExtra(DevicePolicyManager.EXTRA_PROVISIONING_SKIP_ENCRYPTION, true)
            }
        }
    }

    fun createAdminActivationIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Aktifkan admin MARKALI SPACE untuk mengelola profil kerja resmi Android."
            )
        }
    }

    suspend fun clearProfileAppData(packageName: String): Result<String> {
        if (!dpm.isProfileOwnerApp(context.packageName) && !dpm.isDeviceOwnerApp(context.packageName)) {
            return Result.failure(IllegalStateException("Operasi ini membutuhkan hak Profile Owner atau Device Owner."))
        }
        return suspendCancellableCoroutine { cont ->
            val started = runCatching {
                dpm.clearApplicationUserData(
                    admin,
                    packageName,
                    ContextCompat.getMainExecutor(context)
                ) { pkg, succeeded ->
                    if (cont.isActive) {
                        if (succeeded) cont.resume(Result.success("Data aplikasi $pkg berhasil direset."))
                        else cont.resume(Result.failure(IllegalStateException("Sistem menolak reset data $pkg.")))
                    }
                }
            }
            if (started.isFailure && cont.isActive) {
                cont.resume(Result.failure(started.exceptionOrNull() ?: IllegalStateException("Gagal memanggil API reset.")))
            }
        }
    }

    fun removeManagedProfile(): Result<Unit> {
        if (!dpm.isProfileOwnerApp(context.packageName)) {
            return Result.failure(IllegalStateException("Hanya Profile Owner di dalam Work Profile yang dapat menghapus profil kerja."))
        }
        return runCatching {
            dpm.wipeData(0)
        }
    }
}
