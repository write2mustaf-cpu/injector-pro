package com.haqinpro.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.haqinpro.app.build.BuildService
import com.haqinpro.app.ui.locale.AppLocales
import com.haqinpro.app.ui.nav.HaqinRoot
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocales.localizedContext(newBase, AppLocales.persistedTag(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        BuildService.ensureChannel(this)
        setContent {
            Surface(Modifier.fillMaxSize()) {
                HaqinRoot()
            }
        }
    }
}
