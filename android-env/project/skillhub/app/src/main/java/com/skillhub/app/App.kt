package com.skillhub.app

import android.app.Application
import com.skillhub.app.store.Session
import com.skillhub.app.ui.Theme

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Theme.apply(this)
        Session.init(this)
    }
}
