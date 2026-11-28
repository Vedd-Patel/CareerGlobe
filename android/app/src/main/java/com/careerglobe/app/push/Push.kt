package com.careerglobe.app.push

import android.content.Context
import com.careerglobe.app.BuildConfig
import com.careerglobe.app.data.Api
import com.careerglobe.app.data.jsonOf
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

/** Registers this device's push token with the API. Returns a message for the user when it cannot. */
suspend fun registerPush(context: Context, api: Api): String {
    if (!BuildConfig.FIREBASE) return ""
    return try {
        val token = FirebaseMessaging.getInstance().token.await()
        if (token.isNotEmpty()) api.raw("POST", "/v1/push-tokens", body = jsonOf("platform" to "android", "token" to token))
        ""
    } catch (e: Exception) {
        "Couldn't turn on notifications on this device."
    }
}
