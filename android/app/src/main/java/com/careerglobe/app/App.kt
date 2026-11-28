package com.careerglobe.app

import android.app.Application
import com.careerglobe.app.auth.Session
import com.careerglobe.app.data.Api
import com.careerglobe.app.data.DraftHolder
import com.careerglobe.app.data.PrefsRepo
import com.google.firebase.FirebaseApp

/** Holds the few app-wide objects: the API client and the signed-in session. */
class App : Application() {
    lateinit var api: Api
    lateinit var session: Session
    lateinit var prefs: LocalPrefs
    lateinit var prefsRepo: PrefsRepo
    val draft = DraftHolder()

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.FIREBASE) FirebaseApp.initializeApp(this)
        org.maplibre.android.MapLibre.getInstance(this)
        prefs = LocalPrefs(this)
        api = Api()
        session = Session(this, api)
        prefsRepo = PrefsRepo(api)
    }
}
