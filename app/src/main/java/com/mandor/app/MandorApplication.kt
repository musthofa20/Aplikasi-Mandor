package com.mandor.app

import android.app.Application
import com.mandor.app.di.AppContainer
import com.mandor.app.di.DefaultAppContainer
import com.mandor.app.notification.AttendanceReminderNotifier

class MandorApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
        AttendanceReminderNotifier.ensureChannel(this)
    }
}
