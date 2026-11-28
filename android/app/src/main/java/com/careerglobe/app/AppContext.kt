package com.careerglobe.app

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf

val LocalApp = staticCompositionLocalOf<App> { error("App not provided") }

/** Small on-device flags (first run, onboarding skipped, recent searches). Not secrets. */
class LocalPrefs(context: Context) {
    private val p = context.getSharedPreferences("cg.local", Context.MODE_PRIVATE)
    var welcomed: Boolean get() = p.getBoolean("welcomed", false); set(v) = p.edit().putBoolean("welcomed", v).apply()
    var onboardingSkipped: Boolean get() = p.getBoolean("onboardingSkipped", false); set(v) = p.edit().putBoolean("onboardingSkipped", v).apply()
    var hintSeen: Boolean get() = p.getBoolean("hintSeen", false); set(v) = p.edit().putBoolean("hintSeen", v).apply()
    var region: String get() = p.getString("region", "in") ?: "in"; set(v) = p.edit().putString("region", v).apply()
    var theme: String get() = p.getString("theme", "light") ?: "light"; set(v) = p.edit().putString("theme", v).apply()
    var recent: List<String>
        get() = (p.getString("recent", "") ?: "").split('\n').filter { it.isNotBlank() }
        set(v) = p.edit().putString("recent", v.take(8).joinToString("\n")).apply()
}
