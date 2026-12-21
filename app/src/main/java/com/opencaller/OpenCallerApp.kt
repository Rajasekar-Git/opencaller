package com.opencaller

import android.app.Application
import com.opencaller.data.AppDatabase
import com.opencaller.data.Repository
import com.opencaller.data.Settings
import com.opencaller.screening.SpamNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class OpenCallerApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val repository by lazy { Repository(AppDatabase.get(this)) }
    val settings by lazy { Settings(this) }

    override fun onCreate() {
        super.onCreate()
        SpamNotifier.createChannel(this)
        appScope.launch { repository.seedFromAssets(this@OpenCallerApp, settings) }
    }
}

val android.content.Context.app: OpenCallerApp get() = applicationContext as OpenCallerApp
