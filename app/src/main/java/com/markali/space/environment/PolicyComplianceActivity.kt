package com.markali.space.environment

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.markali.space.catalog.WorkCatalogScreen

class PolicyComplianceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val admin = MarkaliDeviceAdminReceiver.componentName(this)
        val isWorkPO = dpm.isProfileOwnerApp(packageName) &&
            !dpm.isDeviceOwnerApp(packageName)

        if (isWorkPO) {
            runCatching {
                dpm.setProfileName(admin, "MARKALI SPACE")
                @Suppress("DEPRECATION")
                dpm.setProfileEnabled(admin)
                dpm.clearUserRestriction(admin, android.os.UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
                dpm.clearUserRestriction(admin, android.os.UserManager.DISALLOW_INSTALL_APPS)
            }
            setResult(RESULT_OK)
            setContent {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B1110))
                        .systemBarsPadding()
                ) {
                    WorkCatalogScreen(
                        onClose = {
                            setResult(RESULT_OK)
                            finish()
                        }
                    )
                }
            }
        } else {
            setResult(RESULT_OK)
            finish()
        }
    }
}
