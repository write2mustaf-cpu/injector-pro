package com.haqinpro.app

import android.app.Application
import com.haqinpro.app.build.BuildService
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class HaqinApp : Application() {
    override fun onCreate() {
        super.onCreate()
        BuildService.ensureChannel(this)
    }
}
