package app.wheretowatch

import android.app.Application

class App : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var tmdb: Tmdb
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Prefs(this)
        tmdb = Tmdb { prefs.token }
    }

    companion object {
        lateinit var instance: App
            private set
    }
}
