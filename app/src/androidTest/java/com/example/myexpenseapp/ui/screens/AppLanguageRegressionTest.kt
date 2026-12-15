package com.example.myexpenseapp.ui.screens

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.CycleType
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.entity.languageOptionName
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.ui.components.*
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*
import java.util.Locale

class AppLanguageRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val han=Regex("[\\p{IsHan}]")
    private fun language(code: String,opposingLocale: Boolean=false)=compose.runOnUiThread {
        AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,code)
        if(opposingLocale)Locale.setDefault(if(code=="en")Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH)
    }
    private fun visibleText(): List<String> = compose.onAllNodes(
        SemanticsMatcher.keyIsDefined(SemanticsProperties.Text),useUnmergedTree=true)
        .fetchSemanticsNodes().flatMap {node->node.config[SemanticsProperties.Text].map {it.text}}
    @Before fun prepare() {
        compose.runOnUiThread {
            AppSettings.init(compose.activity)
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        language("en")
    }
    @After fun restore() {compose.runOnUiThread {AppSettings.init(compose.activity)}}

    @Test fun reminderAndNotificationDatesIgnoreTheOppositeSystemLanguage() {
        val timestamp=System.currentTimeMillis()+86_400_000
        compose.setContent {MyExpenseAppTheme {AppFeedbackProvider {
            Column(Modifier.width(320.dp).padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                BillReminderTimeFields(timestamp,{},{})
                NotificationCardContent(UserNotification(-994,1,"BILL_REMINDER",title="gg",createdAt=timestamp),
                    reminderCycle=CycleType.WEEKLY)
            }
        }}}
        listOf("en","zh","en").forEach {code->
            language(code,opposingLocale=true)
            if(code=="en") {
                compose.onNodeWithText("Weekly reminder").assertIsDisplayed()
                assertFalse(visibleText().joinToString(),visibleText().any {han.containsMatchIn(it)})
                compose.onNodeWithTag("bill-reminder-time-value",true).assertTextContains("M",substring=true)
            } else {
                compose.onNodeWithText("每周提醒").assertIsDisplayed()
                compose.onNodeWithTag("bill-reminder-time-value",true).assertTextContains("午",substring=true)
                compose.onNodeWithTag("notification-time--994",true).assertTextContains("月",substring=true)
                compose.onNodeWithText("Weekly reminder").assertDoesNotExist()
            }
        }
    }

    @Test fun materialDateAndTimePickersUseAppLanguageInsteadOfTheHostContext() {
        var date by mutableStateOf(true)
        compose.setContent {
            val context=LocalContext.current
            val source=LocalConfiguration.current
            val selected=AppSettings.currentLanguage
            val config=remember(source,selected) {Configuration(source).apply {
                setLocale(if(selected=="en")Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH)
                screenWidthDp=320
            }}
            val opposite=remember(context,config) {context.createConfigurationContext(config)}
            CompositionLocalProvider(LocalContext provides opposite,LocalConfiguration provides config) {
                MyExpenseAppTheme {AppFeedbackProvider {
                    if(date)MooOnDatePickerDialog(2026,10,26,onDismiss={},onSelected={_,_,_->date=false})
                    else MooOnTimePickerDialog(9,0,onDismiss={},onSelected={_,_->})
                }}
            }
        }
        compose.onNodeWithText("Choose date").assertIsDisplayed()
        assertFalse(visibleText().joinToString(),visibleText().any {han.containsMatchIn(it)})
        compose.onNodeWithTag("dialog-date-confirm").assertIsEnabled().performClick()
        compose.onNodeWithText("Choose time").assertIsDisplayed()
        compose.onNodeWithText("AM").assertIsDisplayed()
        compose.onNodeWithText("PM").assertIsDisplayed()
        assertFalse(visibleText().joinToString(),visibleText().any {han.containsMatchIn(it)})
        language("zh",opposingLocale=true)
        compose.onNodeWithText("选择时间").assertIsDisplayed()
        compose.onNodeWithText("上午").assertIsDisplayed()
        compose.onNodeWithText("下午").assertIsDisplayed()
        compose.onNodeWithText("AM").assertDoesNotExist()
        compose.onNodeWithText("PM").assertDoesNotExist()
        compose.runOnIdle {date=true}
        compose.onNodeWithText("选择日期").assertIsDisplayed()
        compose.onNodeWithText("Choose date").assertDoesNotExist()
    }

    @Test fun currencyAndLanguageNamesRefreshInBothDirections() {
        compose.setContent {MyExpenseAppTheme {
            Column {AppSettings.SUPPORTED_CURRENCIES.forEach {Text(it.code+" "+it.displayName)}
                AppSettings.SUPPORTED_LANGUAGES.forEach {Text(languageOptionName(it.code,AppSettings.currentLanguage))}}
        }}
        assertFalse(visibleText().any {han.containsMatchIn(it)})
        language("zh")
        compose.onNodeWithText("MYR 马来西亚令吉").assertIsDisplayed()
        compose.onNodeWithText("USD 美元").assertIsDisplayed()
        compose.onNodeWithText("中文").assertIsDisplayed()
        language("en")
        compose.onNodeWithText("MYR Malaysian Ringgit").assertIsDisplayed()
        compose.onNodeWithText("Chinese").assertIsDisplayed()
        assertFalse(visibleText().any {han.containsMatchIn(it)})
    }

    @Test fun appearancePickerIdentifiesCreamAndBrownAsDefaults() {
        compose.setContent {MyExpenseAppTheme {AppFeedbackProvider {MooOnAppearanceDialog {}}}}
        listOf("CREAM","COCOA").forEach {style->
            compose.onNode(hasText("Default") and hasAnyAncestor(hasTestTag("appearance-theme-"+style)),
                useUnmergedTree=true).assertExists()
        }
        language("zh")
        listOf("CREAM","COCOA").forEach {style->
            compose.onNode(hasText("默认") and hasAnyAncestor(hasTestTag("appearance-theme-"+style)),
                useUnmergedTree=true).assertExists()
        }
        compose.onNodeWithText("Default").assertDoesNotExist()
    }
}
