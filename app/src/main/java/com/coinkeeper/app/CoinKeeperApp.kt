package com.coinkeeper.app

import android.app.Application
import com.coinkeeper.app.data.AppDatabase

class CoinKeeperApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: CoinKeeperApp
            private set
    }
}
