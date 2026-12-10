package com.example.myexpenseapp

import android.app.Application

class AppApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        com.example.myexpenseapp.data.reminder.AchievementNotificationHelper.refreshNotificationBranding(this)
    }
}
