package com.markali.space

import android.app.Application
import com.markali.space.core.AppContainer

class MarkaliSpaceApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
