package com.khushu8.videodownloader

import android.app.Application
import com.khushu8.videodownloader.data.Settings
import com.khushu8.videodownloader.download.Downloads
import com.khushu8.videodownloader.download.Notifications
import com.khushu8.videodownloader.engine.Engine
import kotlinx.coroutines.runBlocking

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // Tiny file; reading it up front means the first screen already has the right theme.
        runBlocking { Settings.load(this@App) }
        Notifications.createChannels(this)
        Downloads.init(this)
        Engine.start(this)
    }
}
