package com.example

import android.app.Application
import com.example.core.NotificationHelper

class DrDataApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
    }
}
