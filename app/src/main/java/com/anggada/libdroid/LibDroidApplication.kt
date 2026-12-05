package com.anggada.libdroid

import android.app.Application
import com.anggada.libdroid.sync.SyncScheduler

class LibDroidApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Registers the once-a-day 07:05 WIB auto-pilot job (KEEP = never reset by relaunches).
        SyncScheduler.scheduleDaily(this)
    }
}
