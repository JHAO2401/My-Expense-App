package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.chat.LiveChatSnapshot
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.theme.ExpenseGreenSoft
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import com.example.myexpenseapp.ui.theme.mooOnPalette
import org.junit.*
import org.junit.Assert.*
import kotlin.math.abs

class IconContrastRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}

    private fun contrast(a: Color,b: Color): Float =
        (maxOf(a.luminance(),b.luminance())+.05f)/(minOf(a.luminance(),b.luminance())+.05f)

    private fun assertInk(tag: String,expected: Color,fill: Color) {
        val pixels=compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        var count=0
        for(y in 0 until pixels.height)for(x in 0 until pixels.width) {
            val c=pixels[x,y]
            if(abs(c.red-expected.red)<.035f && abs(c.green-expected.green)<.035f &&
                abs(c.blue-expected.blue)<.035f && c.alpha>.95f)count++
        }
        assertTrue(tag+" foreground contrast",contrast(expected,fill)>=4.5f)
        assertTrue(tag+" must render its readable foreground",count>10)
    }

    @Test fun sendArrowAndBusySpinnerAreReadableInEveryThemeAtLargeText() {
        var appearance by mutableStateOf(AppearanceStyle.CREAM)
        var sending by mutableStateOf(false)
        var sent=""
        val owner=AppUser(887711,"owner@test.invalid","","Alice")
        val peer=AppUser(887712,"peer@test.invalid","","Mei")
        compose.setContent {MyExpenseAppTheme(appearance=appearance) {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                Box(Modifier.width(320.dp).fillMaxHeight()) {
                    ChatConversationContent(owner,peer,LiveChatSnapshot(),sending=sending,
                        onSend={message,clear->sent=message;clear()})
                }
            }
        }}
        AppearanceStyle.entries.forEach {style->
            compose.runOnIdle {appearance=style;sending=false}
            val p=mooOnPalette(style)
            compose.onNodeWithTag("send-message").assertIsDisplayed().assertIsEnabled()
            assertInk("send-message",p.onAccent,p.accent)
            compose.runOnIdle {sending=true}
            compose.onNodeWithTag("send-message").assertIsNotEnabled()
            assertInk("send-message-progress",p.ink,p.raised)
            compose.onNodeWithTag("chat-input").assertIsNotEnabled()
        }
        compose.runOnIdle {sending=false}
        compose.onNodeWithTag("chat-input").performTextInput("Readable send")
        compose.onNodeWithTag("send-message").performClick()
        compose.runOnIdle {assertEquals("Readable send",sent)}
        assertEquals("",compose.onNodeWithTag("chat-input").fetchSemanticsNode().config[
            androidx.compose.ui.semantics.SemanticsProperties.EditableText].text)
    }

    @Test fun sharedBadgesKeepVisibleInkOnThemeAndLegacyBackgrounds() {
        var appearance by mutableStateOf(AppearanceStyle.CREAM)
        compose.setContent {MyExpenseAppTheme(appearance=appearance) {
            val p=mooOnPalette(appearance)
            Column {
                Box(Modifier.testTag("bill-badge")) {IconBadge(ExpenseIcon.Bills,p.raised,p.ink)}
                Box(Modifier.testTag("legacy-badge")) {IconBadge(ExpenseIcon.Receipt,ExpenseGreenSoft,p.positive)}
                listOf("BILL_REMINDER","BUDGET_REACHED","SAVINGS_GOAL_REACHED","FRIEND_REQUEST").forEach {type->
                    Box(Modifier.testTag(type)) {NotificationIconBadge(type,size=44.dp)}
                }
            }
        }}
        AppearanceStyle.entries.forEach {style->
            compose.runOnIdle {appearance=style}
            val p=mooOnPalette(style)
            val fills=mapOf("bill-badge" to p.raised,"legacy-badge" to ExpenseGreenSoft,
                "BILL_REMINDER" to p.positive.copy(alpha=.14f).compositeOver(p.surface),
                "BUDGET_REACHED" to p.accent.copy(alpha=.14f).compositeOver(p.surface),
                "SAVINGS_GOAL_REACHED" to p.positive.copy(alpha=.14f).compositeOver(p.surface),
                "FRIEND_REQUEST" to p.muted.copy(alpha=.14f).compositeOver(p.surface))
            fills.forEach { (tag,fill)->
                val pixels=compose.onNodeWithTag(tag).captureToImage().toPixelMap()
                var visibleInk=0
                for(y in pixels.height/4 until pixels.height*3/4)
                    for(x in pixels.width/4 until pixels.width*3/4)
                        if(contrast(pixels[x,y],fill)>=4.5f)visibleInk++
                assertTrue(style.name+" "+tag+" needs distinct icon strokes",visibleInk>20)
            }
        }
    }

    @Test fun commonIconsFollowTheirButtonAndSelectedContainerForeground() {
        var appearance by mutableStateOf(AppearanceStyle.CREAM)
        compose.setContent {MyExpenseAppTheme(appearance=appearance) {
            Row {
                Button({},Modifier.size(56.dp).testTag("primary-icon"),contentPadding=PaddingValues(0.dp)) {
                    ExpenseIcon(ExpenseIcon.Add,Modifier.size(24.dp))
                }
                Surface(Modifier.size(48.dp).testTag("selected-category"),
                    color=MaterialTheme.colorScheme.primary,contentColor=MaterialTheme.colorScheme.onPrimary) {
                    Box(contentAlignment=androidx.compose.ui.Alignment.Center) {CategoryGlyph("🧾")}
                }
            }
        }}
        AppearanceStyle.entries.forEach {style->
            compose.runOnIdle {appearance=style}
            val p=mooOnPalette(style)
            assertInk("primary-icon",p.onAccent,p.accent)
            assertInk("selected-category",p.onAccent,p.accent)
        }
    }
}
