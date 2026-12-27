package com.markali.space.environment

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.markali.space.domain.AdbUserCommandPlan
import com.markali.space.domain.EnvironmentSnapshot
import com.markali.space.domain.ProfileAppEntry
import com.markali.space.domain.UserProfileInfo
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
        val current = Process.myUserHandle()
        val profiles = runCatching { userManager.userProfiles }.getOrDefault(emptyList())
        val secondaryHandles: List<UserHandle> = if (isDo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dpm.getSecondaryUsers(admin).orEmpty() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val secondarySerials = secondaryHandles.map { userManager.getSerialNumberForUser(it) }.toSet()

        val allHandles = (profiles + secondaryHandles).distinctBy { userManager.getSerialNumberForUser(it) }
        val profileInfos = allHandles.map { handle ->
            val serial = userManager.getSerialNumberForUser(handle)
            val isCurr = handle == current
            val isSecDo = secondarySerials.contains(serial)
            val activities = runCatching { launcherApps.getActivityList(null, handle) }.getOrDefault(emptyList())
            val pkgSet = activities.map { it.applicationInfo.packageName }.toSet()
            val quiet = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { userManager.isQuietModeEnabled(handle) }.getOrDefault(false)
            } else {
                false
            }
            val running = runCatching { userManager.isUserRunning(handle) }.getOrDefault(isCurr)
            val label = when {
                isCurr && isPo -> "Work Profile (MARKALI)"
                isCurr -> "Personal (Utama)"
                isSecDo -> "User Secondary #$serial"
                else -> "Profil Sistem #$serial"
            }
            UserProfileInfo(
                serialNumber = serial,
                label = label,
                isCurrentProfile = isCurr,
                isQuietMode = quiet,
                isRunning = running,
                appCount = pkgSet.size,
                hasWhatsApp = pkgSet.contains("com.whatsapp"),
                hasWhatsAppBusiness = pkgSet.contains("com.whatsapp.w4b"),
                isSecondaryManagedByDo = isSecDo
            )
        }.sortedByDescending { it.isCurrentProfile }

        val supported = context.packageManager.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
        val multiUserSupported = runCatching { UserManager.supportsMultipleUsers() }.getOrDefault(false)
        val hasOtherExisting = !isPo && !isDo && profiles.size > 1
        val canResolveProvision = createProvisionIntent().resolveActivity(context.packageManager) != null
        val canProvision = supported && !isPo && !isDo && !hasOtherExisting && canResolveProvision

        val managedPkgs = if (isPo || isDo) {
            runCatching {
                launcherApps.getActivityList(null, current)
                    .map { it.applicationInfo.packageName }
                    .distinct()
                    .sorted()
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val sdkNote = when {
            Build.VERSION.SDK_INT >= 36 -> "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) - mode kompatibilitas"
            Build.VERSION.SDK_INT >= 34 -> "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) - Multi-User & FGS aktif"
            Build.VERSION.SDK_INT >= 31 -> "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) - GET_PROVISIONING_MODE aktif"
            else -> "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) - Legacy provisioning aktif"
        }

        val status = when {
            isDo -> "Device Owner Aktif • Multi-User Native"
            isPo -> "Work Profile Aktif (Profile Owner)"
            hasOtherExisting -> "Slot Profil Kerja Terisi (${profiles.size} profil)"
            supported -> "Siap Buat Work Profile / User Baru"
            multiUserSupported -> "Multi-User Didukung • Non-Work Profile"
            else -> "Perangkat Membatasi Managed Profile"
        }

        return EnvironmentSnapshot(
            isManagedProfileOwner = isPo,
            isDeviceOwner = isDo,
            isAdminActive = isAdmin,
            profileCount = profileInfos.size,
            activeProfileTag = when {
                isDo -> "DEVICE_OWNER"
                isPo -> "WORK_PROFILE"
                else -> "PERSONAL"
            },
            workProfileSupported = supported,
            canCreateManagedProfile = canProvision,
            sdkCompatibilityNote = sdkNote,
            managedPackages = managedPkgs,
            statusText = status,
            supportsMultipleUsers = multiUserSupported,
            hasOtherExistingProfile = hasOtherExisting,
            profiles = profileInfos,
            secondaryUsersCount = secondaryHandles.size
        )
    }

    fun listProfileAppEntries(): List<ProfileAppEntry> {
        val current = Process.myUserHandle()
        val isPo = dpm.isProfileOwnerApp(context.packageName)
        return runCatching {
            userManager.userProfiles.flatMap { handle ->
                val serial = userManager.getSerialNumberForUser(handle)
                val isCurr = handle == current
                val tag = when {
                    isCurr && isPo -> "Work Profile"
                    isCurr -> "Personal"
                    else -> "Profil #$serial"
                }
                launcherApps.getActivityList(null, handle).map { info ->
                    ProfileAppEntry(
                        userSerial = serial,
                        userLabel = tag,
                        label = info.label?.toString().orEmpty().ifBlank { info.applicationInfo.packageName },
                        packageName = info.applicationInfo.packageName,
                        activityClassName = info.componentName.className,
                        isCurrentProfile = isCurr
                    )
                }
            }
                .distinctBy { "${it.userSerial}:${it.packageName}:${it.activityClassName}" }
                .sortedWith(compareByDescending<ProfileAppEntry> { it.isCurrentProfile }.thenBy { it.label.lowercase() })
        }.getOrDefault(emptyList())
    }

    fun listProfileApps(): List<String> = listProfileAppEntries().map {
        "${it.userLabel}: ${it.label} (${it.packageName})"
    }

    fun launchInProfile(userSerial: Long, packageName: String, activityClassName: String): Result<Unit> {
        val handle = userManager.getUserForSerialNumber(userSerial)
            ?: return Result.failure(IllegalStateException("Profil #$userSerial tidak ditemukan."))
        return runCatching {
            launcherApps.startMainActivity(ComponentName(packageName, activityClassName), handle, null, null)
        }
    }

    fun launchPackageInProfile(userSerial: Long, packageName: String): Result<Unit> {
        val handle = userManager.getUserForSerialNumber(userSerial)
            ?: return Result.failure(IllegalStateException("Profil #$userSerial tidak ditemukan."))
        val activities = runCatching { launcherApps.getActivityList(packageName, handle) }.getOrDefault(emptyList())
        val first = activities.firstOrNull()
            ?: return Result.failure(IllegalStateException("$packageName tidak terpasang di Profil #$userSerial."))
        return runCatching {
            launcherApps.startMainActivity(first.componentName, handle, null, null)
        }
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
                "Aktifkan admin MARKALI SPACE untuk mengelola profil kerja atau multi-user Android."
            )
        }
    }

    fun createSecondaryUser(
        name: String,
        skipSetupWizard: Boolean = true,
        leaveSystemApps: Boolean = true
    ): Result<Long> {
        if (!dpm.isDeviceOwnerApp(context.packageName)) {
            return Result.failure(
                IllegalStateException("Pembuatan User langsung di dalam app butuh status Device Owner. Gunakan wizard Termux/ADB tanpa root.")
            )
        }
        val cleanName = name.trim().ifBlank { "MARKALI-2" }
        return runCatching {
            var flags = 0
            if (skipSetupWizard) flags = flags or DevicePolicyManager.SKIP_SETUP_WIZARD
            if (leaveSystemApps && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                flags = flags or DevicePolicyManager.LEAVE_ALL_SYSTEM_APPS_ENABLED
            }
            val newHandle = dpm.createAndManageUser(admin, cleanName, admin, null, flags)
                ?: error("Sistem Android menolak membuat user \"$cleanName\" (cek batas max_users perangkat).")
            userManager.getSerialNumberForUser(newHandle)
        }
    }

    fun switchToUser(userSerial: Long): Result<Unit> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return Result.failure(IllegalStateException("Switch user native membutuhkan Android 9 (API 28+)."))
        }
        if (!dpm.isDeviceOwnerApp(context.packageName)) {
            return Result.failure(IllegalStateException("Pindah user langsung membutuhkan hak Device Owner."))
        }
        val handle = findSecondaryHandle(userSerial)
            ?: return Result.failure(IllegalStateException("User #$userSerial tidak ditemukan di daftar Device Owner."))
        return runCatching {
            val ok = dpm.switchUser(admin, handle)
            if (!ok) error("Sistem menolak pindah ke User #$userSerial.")
        }
    }

    fun removeSecondaryUser(userSerial: Long): Result<Unit> {
        if (!dpm.isDeviceOwnerApp(context.packageName)) {
            return Result.failure(IllegalStateException("Hapus user langsung membutuhkan hak Device Owner."))
        }
        val handle = findSecondaryHandle(userSerial)
            ?: return Result.failure(IllegalStateException("User #$userSerial tidak ditemukan atau tidak dikelola Device Owner."))
        return runCatching {
            val ok = dpm.removeUser(admin, handle)
            if (!ok) error("Sistem menolak menghapus User #$userSerial.")
        }
    }

    private fun findSecondaryHandle(userSerial: Long): UserHandle? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val match = runCatching { dpm.getSecondaryUsers(admin).orEmpty() }
                .getOrDefault(emptyList())
                .firstOrNull { userManager.getSerialNumberForUser(it) == userSerial }
            if (match != null) return match
        }
        return userManager.getUserForSerialNumber(userSerial)
    }

    fun setManagedAppHidden(packageName: String, hidden: Boolean): Result<Boolean> {
        if (!dpm.isProfileOwnerApp(context.packageName) && !dpm.isDeviceOwnerApp(context.packageName)) {
            return Result.failure(IllegalStateException("Operasi sembunyikan/tampilkan app membutuhkan Profile Owner atau Device Owner."))
        }
        return runCatching {
            dpm.setApplicationHidden(admin, packageName, hidden)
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

    fun openUserSettings(): Result<Unit> = openSystemAction(
        action = "android.settings.USER_SETTINGS",
        label = "Multi-User"
    )

    fun openDeveloperSettings(): Result<Unit> = openSystemAction(
        action = Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
        label = "Developer Options / Wireless Debugging"
    )

    fun openAccountsSettings(): Result<Unit> = openSystemAction(
        action = Settings.ACTION_SYNC_SETTINGS,
        label = "Accounts & Work Profile"
    )

    private fun openSystemAction(action: String, label: String): Result<Unit> = runCatching {
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            error("Menu $label disembunyikan ROM ini. Pengaturan utama dibuka.")
        }
    }

    companion object {
        const val MODE_SECONDARY_USER = "SECONDARY_USER"
        const val MODE_MANAGED_PROFILE = "MANAGED_PROFILE"
        const val MODE_DEVICE_OWNER = "DEVICE_OWNER"

        fun buildAdbUserCommandPlan(
            rawName: String,
            mode: String,
            packages: List<String>,
            targetUserId: String
        ): AdbUserCommandPlan {
            val safeName = rawName.trim()
                .replace(Regex("[^a-zA-Z0-9 _-]"), "")
                .replace(Regex("\\s+"), " ")
                .ifBlank { "MARKALI-2" }
            val safeId = targetUserId.trim().filter { it.isDigit() }.ifBlank { "<USER_ID>" }
            val cleanPkgs = packages
                .map { it.trim() }
                .filter { it.matches(Regex("^[a-zA-Z0-9._]+$")) }
                .distinct()

            val installTools = "pkg update -y && pkg install android-tools -y"
            val pairConnect = "adb pair 127.0.0.1:PORT_PAIR KODE_PAIR && adb connect 127.0.0.1:PORT_CONNECT"
            val checkCap = "adb shell pm get-max-users && adb shell pm list users"

            val mainCmd: String
            val manageCmd: String
            val note: String

            when (mode) {
                MODE_MANAGED_PROFILE -> {
                    val cloneLines = cleanPkgs.joinToString("\n") {
                        "  adb shell pm install-existing --user \"\$NEW_ID\" $it"
                    }
                    mainCmd = buildString {
                        append("OUT=\$(adb shell \"pm create-user --profileOf 0 --managed '$safeName'\")\n")
                        append("echo \"\$OUT\"\n")
                        append("NEW_ID=\$(echo \"\$OUT\" | grep -oE '[0-9]+' | tail -n 1)\n")
                        append("if [ -n \"\$NEW_ID\" ] && echo \"\$OUT\" | grep -qi \"Success\"; then\n")
                        append("  echo \"Work Profile baru dibuat: ID=\$NEW_ID\"\n")
                        if (cloneLines.isNotEmpty()) append("$cloneLines\n")
                        append("fi")
                    }
                    manageCmd = buildString {
                        append("adb shell pm list users\n")
                        if (cleanPkgs.isNotEmpty()) {
                            cleanPkgs.forEach { append("adb shell pm install-existing --user $safeId $it\n") }
                        }
                        append("adb shell pm remove-user $safeId")
                    }.trim()
                    note = "Android hanya mengizinkan 1 Work Profile per perangkat. Jika gagal karena Island masih aktif, gunakan mode User Baru (Secondary User)."
                }

                MODE_DEVICE_OWNER -> {
                    mainCmd = "adb shell dpm set-device-owner com.markali.space/.environment.MarkaliDeviceAdminReceiver"
                    manageCmd = "adb shell dpm list-owners"
                    note = "Wajib hapus sementara semua akun Google/Xiaomi di Pengaturan > Akun sebelum menjalankan perintah ini. Setelah aktif, tombol Buat User Baru berjalan native di dalam aplikasi!"
                }

                else -> {
                    val cloneLines = cleanPkgs.joinToString("\n") {
                        "  adb shell pm install-existing --user \"\$NEW_ID\" $it"
                    }
                    mainCmd = buildString {
                        append("OUT=\$(adb shell \"pm create-user '$safeName'\")\n")
                        append("echo \"\$OUT\"\n")
                        append("NEW_ID=\$(echo \"\$OUT\" | grep -oE '[0-9]+' | tail -n 1)\n")
                        append("if [ -n \"\$NEW_ID\" ] && echo \"\$OUT\" | grep -qi \"Success\"; then\n")
                        append("  echo \"User baru dibuat: ID=\$NEW_ID\"\n")
                        if (cloneLines.isNotEmpty()) append("$cloneLines\n")
                        append("  adb shell am switch-user \"\$NEW_ID\"\n")
                        append("fi")
                    }
                    manageCmd = buildString {
                        append("adb shell pm list users\n")
                        append("adb shell am switch-user $safeId\n")
                        if (cleanPkgs.isNotEmpty()) {
                            cleanPkgs.forEach { append("adb shell pm install-existing --user $safeId $it\n") }
                        }
                        append("adb shell pm remove-user $safeId")
                    }.trim()
                    note = "Mode ini membuat User Android baru terpisah (bisa jalan berdampingan dengan Island jika kapasitas max_users perangkat > jumlah user saat ini)."
                }
            }

            val full = buildString {
                append("# === MARKALI SPACE v1.0.1 • $mode ===\n")
                append("# 1. Pastikan android-tools terpasang di Termux\n")
                append("$installTools\n\n")
                append("# 2. Sambungkan Wireless Debugging (lihat Developer Options)\n")
                append("# $pairConnect\n\n")
                append("# 3. Cek batas user perangkat\n")
                append("$checkCap\n\n")
                append("# 4. Eksekusi utama ($safeName)\n")
                append("$mainCmd\n")
            }

            return AdbUserCommandPlan(
                safeName = safeName,
                mode = mode,
                installToolsCmd = installTools,
                pairConnectCmd = pairConnect,
                checkCapacityCmd = checkCap,
                mainActionCmd = mainCmd,
                manageCmd = manageCmd,
                fullScript = full,
                note = note
            )
        }
    }
}
