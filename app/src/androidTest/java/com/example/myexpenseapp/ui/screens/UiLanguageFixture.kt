package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.preferences.AppSettings

// English assertions use the test package's preferences, independent of the user's locale.
internal fun prepareEnglishUiTest(activity: ComponentActivity) {
    AppSettings.init(activity)
    AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context, "en")
}

internal fun restoreUiTestLanguage(activity: ComponentActivity) {
    AppSettings.init(activity)
}
