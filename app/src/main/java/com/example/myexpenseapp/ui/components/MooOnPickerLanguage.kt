package com.example.myexpenseapp.ui.components

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.example.myexpenseapp.data.preferences.AppSettings

/** Material's calendar labels and AM/PM strings use the same language as the surrounding form. */
@Composable
internal fun MooOnPickerLanguage(content: @Composable ()->Unit) {
    val context=LocalContext.current
    val source=LocalConfiguration.current
    val locale=AppSettings.locale
    val configuration=remember(source,locale) {Configuration(source).apply {setLocale(locale)}}
    val localizedContext=remember(context,configuration) {context.createConfigurationContext(configuration)}
    CompositionLocalProvider(LocalConfiguration provides configuration,LocalContext provides localizedContext,
        LocalResources provides localizedContext.resources,content=content)
}
