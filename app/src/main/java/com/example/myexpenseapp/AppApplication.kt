package com.example.myexpenseapp

import android.app.Application

/** Prepare notification branding when the app starts. */
class AppApplication : Application() {
    /** Prepare app-wide notification branding. */
    override fun onCreate() {
        super.onCreate()
        com.example.myexpenseapp.data.reminder.AchievementNotificationHelper.refreshNotificationBranding(this)
    }
}
