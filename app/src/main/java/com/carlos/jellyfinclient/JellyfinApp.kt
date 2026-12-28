package com.carlos.jellyfinclient

import android.app.Application
import com.carlos.jellyfinclient.data.local.OfflineDownloadsManager
import com.carlos.jellyfinclient.data.local.SessionStore
import com.carlos.jellyfinclient.data.repository.JellyfinRepository

class AppContainer(application: Application) {
    val sessionStore = SessionStore(application.applicationContext)
    val offlineDownloads = OfflineDownloadsManager(application.applicationContext)
    val repository = JellyfinRepository(sessionStore)
}

class JellyfinApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
