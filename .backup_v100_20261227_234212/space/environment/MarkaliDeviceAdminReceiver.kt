package com.markali.space.environment

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class MarkaliDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = componentName(context)
        runCatching {
            dpm.setProfileName(admin, "MARKALI SPACE")
            @Suppress("DEPRECATION")
            dpm.setProfileEnabled(admin)
        }
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, MarkaliDeviceAdminReceiver::class.java)
    }
}
