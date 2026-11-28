package com.careerglobe.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.careerglobe.app.nav.AppNav
import com.careerglobe.app.theme.CareerGlobeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as App
        setContent {
            CompositionLocalProvider(LocalApp provides app) {
                CareerGlobeTheme(app.prefs.theme) { AppNav() }
            }
        }
    }
}
