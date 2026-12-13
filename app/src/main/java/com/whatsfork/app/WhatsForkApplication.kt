package com.whatsfork.app

import android.app.Application
import com.whatsfork.app.bridge.RustWaBridgeClient
import com.whatsfork.app.bridge.WaBridge
import com.whatsfork.app.data.db.WhatsForkDatabase
import com.whatsfork.app.data.preferences.UserPrefsRepository
import com.whatsfork.app.data.repository.SyncRepository
import com.whatsfork.app.service.WhatsForkForegroundService

class WhatsForkApplication : Application() {
    lateinit var database: WhatsForkDatabase
        private set
    lateinit var prefsRepository: UserPrefsRepository
        private set
    lateinit var bridge: WaBridge
        private set
    lateinit var syncRepository: SyncRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = WhatsForkDatabase.getInstance(this)
        prefsRepository = UserPrefsRepository(this)
        bridge = RustWaBridgeClient()
        syncRepository = SyncRepository(
            context = this,
            db = database,
            bridge = bridge,
            prefs = prefsRepository
        )
        WhatsForkForegroundService.scheduleWatchdog(this)
    }
}
