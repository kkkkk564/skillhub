package com.skillhub.app

import android.app.Application
import com.skillhub.app.store.Session

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
    }
}
