package com.haqinpro.app

import android.app.Application
import com.haqinpro.app.build.BuildService
import com.haqinpro.security.SecuritySuite
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class HaqinApp : Application() {

    @Inject
    lateinit var security: SecuritySuite

    private val background = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        BuildService.ensureChannel(this)
        // Starts off the main thread so the first frame is never delayed by file hashing, and
        // the verdict is ready by the time the first screen composes.
        security.engine.warmUp(background)
    }
}
