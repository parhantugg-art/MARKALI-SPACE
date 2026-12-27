package com.markali.space.device

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.markali.space.BuildConfig
import com.markali.space.domain.DeviceInfoSnapshot

class DeviceInfoProvider(private val context: Context) {
    fun read(environmentSummary: String): DeviceInfoSnapshot {
        val stat = StatFs(Environment.getDataDirectory().path)
        val availStorage = stat.availableBlocksLong * stat.blockSizeLong
        val totalStorage = stat.blockCountLong * stat.blockSizeLong

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        return DeviceInfoSnapshot(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            availableStorageBytes = availStorage,
            totalStorageBytes = totalStorage,
            availableRamBytes = memInfo.availMem,
            totalRamBytes = memInfo.totalMem,
            lowMemory = memInfo.lowMemory,
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE,
            environmentSummary = environmentSummary
        )
    }
}
