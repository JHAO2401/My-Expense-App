package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.*
import org.junit.Assert.*

class ToolsLanguageRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private fun language(code:String)=compose.runOnUiThread {
        AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,code)
    }
    @Before fun setup() {compose.runOnUiThread {
        AppSettings.init(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    };language("en")}
    @After fun restore() {compose.runOnUiThread {AppSettings.init(compose.activity)}}
    @Test fun twoMatchingCardsHaveNoSwitchesAndChangeLanguageWithoutMixingCopy() {
        var scale by mutableFloatStateOf(1f);var insights=0;var converter=0
        compose.setContent {MyExpenseAppTheme(darkTheme=true) {AppFeedbackProvider {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,scale)) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {SmartToolsOptions({insights++},{converter++})}
            }
        }}}
        fun aligned() {
            val first=compose.onNodeWithTag("smart-insights").fetchSemanticsNode().boundsInRoot
            val second=compose.onNodeWithTag("smart-converter").fetchSemanticsNode().boundsInRoot
            assertEquals(first.left,second.left,1f);assertEquals(first.width,second.width,1f);assertEquals(first.height,second.height,1f)
        }
        compose.onNodeWithText("Expense Insights").assertIsDisplayed()
        compose.onNodeWithText("Currency Converter").assertIsDisplayed();aligned()
        compose.onNodeWithText("More Features").assertDoesNotExist()
        compose.onNodeWithText("Auto Split").assertDoesNotExist()
        compose.onNodeWithText("Bill Reminder").assertDoesNotExist()
        compose.onNodeWithTag("smart-insights").performClick();compose.onNodeWithTag("smart-converter").performClick()
        compose.runOnIdle {assertEquals(1,insights);assertEquals(1,converter);scale=1.6f}
        aligned();language("zh")
        compose.onNodeWithText("消费分析").assertIsDisplayed();compose.onNodeWithText("汇率转换器").assertIsDisplayed()
        compose.onNodeWithText("Expense Insights").assertDoesNotExist();aligned()
        language("en");compose.onNodeWithText("Currency Converter").assertIsDisplayed()
        compose.onNodeWithText("汇率转换器").assertDoesNotExist()
    }
    @Test fun validationFeedbackChangesLanguageWithTheApp() {
        compose.setContent {MyExpenseAppTheme(darkTheme=true) {AppFeedbackProvider {
            val feedback=com.example.myexpenseapp.ui.components.rememberAppFeedback()
            LaunchedEffect(Unit) {feedback.error("Assign all item quantities before confirming.")}
        }}}
        compose.onNodeWithText("Assign all item quantities before confirming.").assertIsDisplayed()
        language("zh");compose.onNodeWithText("请先分配全部商品数量，再确认。").assertIsDisplayed()
        language("en");compose.onNodeWithText("Assign all item quantities before confirming.").assertIsDisplayed()
    }
    @Test fun systemNotificationTextFollowsTheSelectedLanguage() {
        val notice=UserNotification(9,1,"BUDGET_REACHED",title="Budget reached",message="You've reached your monthly budget.",
            financeDetail=buildJsonObject {put("periodType","DAILY")})
        compose.setContent {MyExpenseAppTheme(darkTheme=true) {AppFeedbackProvider {NotificationCardContent(notice)}}}
        compose.onNodeWithText("Daily budget reached").assertIsDisplayed()
        language("zh")
        compose.onNodeWithText("已达每日预算").assertIsDisplayed()
        compose.onNodeWithText("Daily budget reached").assertDoesNotExist()
        language("en");compose.onNodeWithText("Daily budget reached").assertIsDisplayed()
    }
}
