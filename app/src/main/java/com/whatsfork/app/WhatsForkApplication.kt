package com.whatsfork.app

import android.app.Application
import com.whatsfork.app.bridge.WaBridge
import com.whatsfork.app.bridge.WhatsmeowBridgeClient
import com.whatsfork.app.data.db.WhatsForkDatabase
import com.whatsfork.app.data.preferences.UserPrefsRepository
import com.whatsfork.app.data.repository.SyncRepository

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
        bridge = WhatsmeowBridgeClient()
        syncRepository = SyncRepository(
            context = this,
            db = database,
            bridge = bridge,
            prefs = prefsRepository
        )
    }
}
