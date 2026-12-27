package com.markali.space.environment

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Bundle

class PolicyComplianceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = MarkaliDeviceAdminReceiver.componentName(this)
        if (dpm.isProfileOwnerApp(packageName)) {
            runCatching {
                dpm.setProfileName(admin, "MARKALI SPACE")
                @Suppress("DEPRECATION")
                dpm.setProfileEnabled(admin)
            }
        }
        setResult(RESULT_OK)
        finish()
    }
}
