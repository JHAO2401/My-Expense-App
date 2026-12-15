package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class GlassNavigationRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Before fun setup() { compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } }
    @After fun restore() { compose.runOnUiThread { restoreUiTestLanguage(compose.activity) } }
    private fun content(dark: Boolean = true, body: @Composable () -> Unit) = compose.setContent {
        MyExpenseAppTheme(darkTheme = dark) { AppFeedbackProvider { body() } }
    }

    @Test fun indicatorFollowsTheFingerBetweenTabsAndCommitsOnlyOnRelease() {
        var selected by mutableIntStateOf(0)
        var navigations = 0
        content { MainNavigationFrame(true, selected, { selected = it; navigations++ }, {}, {}, {}) {
            Box(Modifier.fillMaxSize().background(Color(0xFF17201C)))
        } }
        val nav = compose.onNodeWithTag("bottom-navigation")
        val marker = compose.onNodeWithTag("bottom-navigation-indicator")
        val home = compose.onNodeWithTag("bottom-tab-0").fetchSemanticsNode().boundsInRoot.center.x
        val groups = compose.onNodeWithTag("bottom-tab-1").fetchSemanticsNode().boundsInRoot.center.x
        nav.performTouchInput {
            down(Offset(width * .1f, height * .8f))
            moveTo(Offset(width * .24f, height * .8f), delayMillis = 250)
        }
        val first = marker.fetchSemanticsNode().boundsInRoot.center.x
        assertTrue("Indicator should be between tabs while held: $first, $home, $groups", first > home && first < groups)
        compose.runOnIdle { assertEquals(0, selected); assertEquals(0, navigations) }
        nav.performTouchInput { moveTo(Offset(width * .27f, height * .8f), delayMillis = 100) }
        val second = marker.fetchSemanticsNode().boundsInRoot.center.x
        assertTrue("Indicator must move continuously before release", second > first && second < groups)
        nav.performTouchInput { up() }
        compose.onNodeWithTag("bottom-tab-1").assertIsSelected()
        compose.runOnIdle { assertEquals(1, selected); assertEquals(1, navigations) }
        assertEquals(groups, marker.fetchSemanticsNode().boundsInRoot.center.x, 1f)
    }

    @Test fun lightSelectionRemainsVisibleAgainstAPaperBackground() {
        content(dark = false) { MainNavigationFrame(true, 0, {}, {}, {}, {}) {
            Box(Modifier.fillMaxSize().background(Color.White))
        } }
        val nav = compose.onNodeWithTag("bottom-navigation")
        val navBounds = nav.fetchSemanticsNode().boundsInRoot
        val marker = compose.onNodeWithTag("bottom-navigation-indicator").fetchSemanticsNode().boundsInRoot
        val bitmap = nav.captureToImage().asAndroidBitmap()
        val x = (marker.right - marker.width * .18f - navBounds.left).toInt().coerceIn(0, bitmap.width - 1)
        val y = (marker.center.y - navBounds.top).toInt().coerceIn(0, bitmap.height - 1)
        val selected = bitmap.getPixel(x, y)
        val glass = bitmap.getPixel((bitmap.width * .4f).toInt(), (bitmap.height * .9f).toInt())
        fun brightness(color: Int) = (android.graphics.Color.red(color) + android.graphics.Color.green(color) +
            android.graphics.Color.blue(color)) / 3
        assertTrue("The selected theme highlight needs a visible contrast against light glass",
            kotlin.math.abs(brightness(selected)-brightness(glass)) > 12)
        listOf("Home", "Groups", "Bills", "Profile").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test fun solidNavigationHidesChangesInTheContentBehindIt() {
        var backdrop by mutableStateOf(Color(0xFF742D2D))
        content { MainNavigationFrame(true, 0, {}, {}, {}, {}) {
            Box(Modifier.fillMaxSize().background(backdrop))
        } }
        fun pixel(): Int {
            val bitmap = compose.onNodeWithTag("bottom-navigation").captureToImage().asAndroidBitmap()
            return bitmap.getPixel((bitmap.width * .4f).toInt(), (bitmap.height * .9f).toInt())
        }
        val red = pixel()
        compose.runOnIdle { backdrop = Color(0xFF254D91) }
        val blue = pixel()
        val difference = kotlin.math.abs(android.graphics.Color.red(red) - android.graphics.Color.red(blue)) +
            kotlin.math.abs(android.graphics.Color.green(red) - android.graphics.Color.green(blue)) +
            kotlin.math.abs(android.graphics.Color.blue(red) - android.graphics.Color.blue(blue))
        assertEquals("Navigation must hide changing page content",0,difference)
        assertEquals(red,blue)
    }

    @Test fun allFourPageLabelsAndTheCenterActionAreAccessibleInEnglishAndChinese() {
        content { MainNavigationFrame(true, 0, {}, {}, {}, {}) {
            Box(Modifier.fillMaxSize().background(Color(0xFF17201C)))
        } }
        listOf("Home", "Groups", "Bills", "Profile").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        val marker=compose.onNodeWithTag("bottom-navigation-indicator").fetchSemanticsNode().boundsInRoot
        val icon=compose.onNodeWithTag("bottom-tab-icon-0",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        val label=compose.onNodeWithTag("bottom-tab-label-0",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        assertEquals("Icon and label should share a centre",icon.center.x,label.center.x,1f)
        assertTrue("The label must have breathing room inside the selection",label.bottom<marker.bottom-3f)
        assertTrue(icon.top>marker.top+3f)
        compose.onNodeWithTag("bottom-center-action").assertHasClickAction().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Scan"))
        compose.runOnUiThread {
            AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context, "zh")
        }
        listOf("首页", "群组", "账单", "我的").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithTag("bottom-center-action").assertHasClickAction().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"扫码"))
    }
}
