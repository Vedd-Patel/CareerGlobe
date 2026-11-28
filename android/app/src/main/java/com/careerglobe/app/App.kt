package com.careerglobe.app

import android.app.Application
import com.careerglobe.app.auth.Session
import com.careerglobe.app.data.Api
import com.google.firebase.FirebaseApp

/** Holds the few app-wide objects: the API client and the signed-in session. */
class App : Application() {
    lateinit var api: Api
    lateinit var session: Session
    lateinit var prefs: LocalPrefs

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.FIREBASE) FirebaseApp.initializeApp(this)
        prefs = LocalPrefs(this)
        api = Api()
        session = Session(this, api)
    }
}
