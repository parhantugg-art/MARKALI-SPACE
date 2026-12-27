package com.markali.space.core

import android.content.Context
import com.markali.space.application.ApplicationManager
import com.markali.space.data.local.MarkaliDatabase
import com.markali.space.data.repository.MarkaliRepositoryImpl
import com.markali.space.device.DeviceInfoProvider
import com.markali.space.domain.MarkaliRepository
import com.markali.space.environment.EnvironmentManager
import com.markali.space.whatsapp.WhatsAppManager

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val cryptoManager = CryptoManager()
    val preferences = AppPreferences(appContext)
    val database: MarkaliDatabase = MarkaliDatabase.getInstance(appContext)
    val repository: MarkaliRepository = MarkaliRepositoryImpl(database, cryptoManager)
    val applicationManager = ApplicationManager(appContext)
    val whatsAppManager = WhatsAppManager(appContext, applicationManager)
    val environmentManager = EnvironmentManager(appContext)
    val deviceInfoProvider = DeviceInfoProvider(appContext)
}
