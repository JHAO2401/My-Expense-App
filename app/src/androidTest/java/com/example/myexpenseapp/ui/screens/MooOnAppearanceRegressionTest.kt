package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextLayoutResult
import com.example.myexpenseapp.data.entity.Wallet
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.data.preferences.ThemeMode
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class MooOnAppearanceRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private var previousMode=ThemeMode.SYSTEM
    private var previousStyle=AppearanceStyle.CREAM

    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        previousMode=AppSettings.currentThemeMode
        previousStyle=AppSettings.currentAppearanceStyle
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {
        if(previousMode==ThemeMode.SYSTEM)AppSettings.setThemeMode(compose.activity,ThemeMode.SYSTEM)
        else AppSettings.setAppearanceStyle(compose.activity,previousStyle)
        restoreUiTestLanguage(compose.activity)
    }}

    @Test fun everyThemeAppliesImmediatelyAndSurvivesPreferencesReload() {
        compose.setContent {
            MyExpenseAppTheme(darkTheme=AppSettings.isDarkTheme(false)) {
                AppFeedbackProvider {MooOnAppearanceDialog {}}
            }
        }
        AppearanceStyle.entries.forEach {style->
            compose.onNodeWithTag("appearance-theme-"+style.name).performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(style,AppSettings.currentAppearanceStyle)
                assertEquals(style.dark,AppSettings.isDarkTheme(false))
                AppSettings.init(compose.activity)
                assertEquals(style,AppSettings.currentAppearanceStyle)
                assertEquals(style.dark,AppSettings.isDarkTheme(false))
            }
            compose.onNodeWithTag("appearance-theme-"+style.name).assertIsSelected()
        }
        compose.onNodeWithTag("appearance-light-heading").assertExists()
        compose.onNodeWithTag("appearance-dark-heading").assertExists()
        compose.onNodeWithTag("appearance-theme-SYSTEM").assertDoesNotExist()
        compose.onNodeWithText("Follow system").assertDoesNotExist()
    }

    @Test fun legacySystemPreferenceIsResolvedOnceToAnExplicitMode() {
        val context=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context
        val prefs=context.getSharedPreferences("expense_app_settings",android.content.Context.MODE_PRIVATE)
        val oldMode=prefs.getString("selected_theme_mode",null)
        val oldStyle=prefs.getString("moo_on_appearance_style",null)
        try {
            prefs.edit().putString("selected_theme_mode","SYSTEM").remove("moo_on_appearance_style").commit()
            compose.runOnUiThread {AppSettings.init(context)}
            val dark=(context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK)==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            val expected=if(dark)ThemeMode.DARK else ThemeMode.LIGHT
            compose.runOnIdle {
                assertEquals(expected,AppSettings.currentThemeMode)
                assertEquals(expected.name,prefs.getString("selected_theme_mode",null))
                assertEquals(dark,AppSettings.currentAppearanceStyle.dark)
                assertEquals(dark,AppSettings.isDarkTheme(!dark))
                AppSettings.init(context)
                assertEquals(expected,AppSettings.currentThemeMode)
            }
        } finally {
            val edit=prefs.edit()
            if(oldMode==null)edit.remove("selected_theme_mode") else edit.putString("selected_theme_mode",oldMode)
            if(oldStyle==null)edit.remove("moo_on_appearance_style") else edit.putString("moo_on_appearance_style",oldStyle)
            edit.commit()
        }
    }

    @Test fun defaultWalletArtworkAndAmountsStayReadableInEveryThemeWithLargeText() {
        var style by mutableStateOf(AppearanceStyle.CREAM)
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                MyExpenseAppTheme(appearance=style) {AppFeedbackProvider {
                    WalletCardCarousel(-992401,listOf(Wallet(id=-992402,userId=-992401,name="Main Wallet",
                        balance=38.80,isDefault=true)),-992402,38.80,0.0,11.20,{},{},{},Modifier.fillMaxWidth().padding(16.dp))
                }}
            }
        }
        AppearanceStyle.entries.forEach {next->
            compose.runOnIdle {style=next}
            compose.onNodeWithTag("wallet-card-name",useUnmergedTree=true).onChild().assertTextEquals("Main Wallet")
            val amount=compose.onNodeWithTag("wallet-balance-amount",useUnmergedTree=true)
            amount.assertTextEquals(AppSettings.formatAmount(38.80))
            val layouts=mutableListOf<TextLayoutResult>()
            amount.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {it(layouts)}
            assertFalse("Wallet amount must not be clipped in "+next.name,layouts.single().hasVisualOverflow)
        }
        // Invoke the card action directly: at 160% text, its geometric centre can overlap the visibility button.
        compose.onNodeWithTag("wallet-card-surface").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) {it()}
        compose.onNodeWithTag("wallet-balance-label",true).assertTextEquals("Total spending")
        val amount=compose.onNodeWithTag("wallet-balance-amount",true)
        amount.assertTextEquals("−"+AppSettings.formatAmount(11.20))
        val layouts=mutableListOf<TextLayoutResult>()
        amount.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {it(layouts)}
        val ink=layouts.single().layoutInput.style.color
        assertTrue("Negative amounts remain red",ink.red>ink.green*1.2f && ink.red>ink.blue*1.1f)
        compose.onNodeWithContentDescription("Hide amounts").performClick()
        compose.onNodeWithTag("wallet-balance-amount",true).assertTextContains("****",substring=true)
    }
}
