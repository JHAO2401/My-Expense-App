package com.example.myexpenseapp.ui.screens

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.components.MooOnMascot
import com.example.myexpenseapp.ui.components.mooOnBackground
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import com.example.myexpenseapp.ui.theme.mooOnPalette
import org.junit.Assert.*
import org.junit.*

class MooOnBackdropRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}

    @Test fun visibleLogoStaysCentredAcrossAllThemeSprites() {
        var style by mutableStateOf(AppearanceStyle.CREAM)
        compose.setContent {MyExpenseAppTheme(appearance=style) {
            Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
                Box(Modifier.background(Color.Magenta)) {
                    MooOnMascot(Modifier.size(144.dp).testTag("logo"),centered=true)
                }
            }
        }}
        AppearanceStyle.entries.forEach {next->
            compose.runOnIdle {style=next}
            val pixels=compose.onNodeWithTag("logo").captureToImage().toPixelMap()
            var left=pixels.width;var top=pixels.height;var right=-1;var bottom=-1
            for(y in 0 until pixels.height) for(x in 0 until pixels.width) {
                val p=pixels[x,y]
                // Ignore transparent fringe composited on the magenta sentinel.
                if(kotlin.math.abs(p.red-1f)+p.green+kotlin.math.abs(p.blue-1f)>.12f) {
                    left=minOf(left,x);right=maxOf(right,x);top=minOf(top,y);bottom=maxOf(bottom,y)
                }
            }
            assertTrue(next.name+" visible logo",right>left && bottom>top)
            assertEquals(next.name+" optical horizontal centre",pixels.width/2f,(left+right+1)/2f,3f)
            assertEquals(next.name+" optical vertical centre",pixels.height/2f,(top+bottom+1)/2f,3f)
            assertTrue(next.name+" remains inside slot",left>pixels.width*.10f && top>pixels.height*.10f)
        }
    }

    @Test fun actualLoginAndSignupKeepTheSameLogoPositionWhenThemesChange() {
        var style by mutableStateOf(AppearanceStyle.CREAM)
        var login by mutableStateOf(true)
        compose.setContent {MyExpenseAppTheme(appearance=style) {
            AppFeedbackProvider {key(login) {LoginScreen(onLogin={},startInLoginMode=login)}}
        }}
        var first: Rect?=null
        listOf(true,false).forEach {mode->
            compose.runOnIdle {login=mode}
            AppearanceStyle.entries.forEach {next->
                compose.runOnIdle {style=next}
                val logo=compose.onNodeWithTag("moo-on-login-logo").fetchSemanticsNode().boundsInRoot
                val slot=compose.onNodeWithTag("auth-logo-slot").fetchSemanticsNode().boundsInRoot
                val page=compose.onNodeWithTag("auth-screen").fetchSemanticsNode().boundsInRoot
                assertEquals(next.name+" page centre",page.center.x,logo.center.x,1f)
                assertEquals(next.name+" slot centre",slot.center.x,logo.center.x,1f)
                val expected=first
                if(expected==null)first=logo else {
                    assertEquals(expected.left,logo.left,1f)
                    assertEquals(expected.top,logo.top,1f)
                    assertEquals(expected.width,logo.width,1f)
                    assertEquals(expected.height,logo.height,1f)
                }
            }
        }
    }

    @Test fun backdropFillsTheViewportAndChangesColourWithoutBecomingFlat() {
        var style by mutableStateOf(AppearanceStyle.CREAM)
        compose.setContent {MyExpenseAppTheme(appearance=style) {
            Box(Modifier.fillMaxSize().mooOnBackground().testTag("backdrop"))
        }}
        val centres=mutableListOf<Color>()
        AppearanceStyle.entries.forEach {next->
            compose.runOnIdle {style=next}
            val pixels=compose.onNodeWithTag("backdrop").captureToImage().toPixelMap()
            val palette=mooOnPalette(next)
            val samples=listOf(.01f to .01f,.50f to .40f,.50f to .65f,.05f to .95f,.95f to .95f)
                .map {(x,y)->pixels[(pixels.width*x).toInt(),(pixels.height*y).toInt()]}
            samples.forEach {pixel->
                assertEquals(next.name+" opaque edge",1f,pixel.alpha,.01f)
                listOf(Triple(pixel.red,palette.background.red,palette.backdropGlow.red),
                    Triple(pixel.green,palette.background.green,palette.backdropGlow.green),
                    Triple(pixel.blue,palette.background.blue,palette.backdropGlow.blue)).forEach {(value,low,high)->
                    assertTrue(next.name+" tint bounds",value>=minOf(low,high)-.015f && value<=maxOf(low,high)+.015f)
                }
            }
            val range=samples.maxOf {it.red+it.green+it.blue}-samples.minOf {it.red+it.green+it.blue}
            assertTrue(next.name+" image detail survives colouring",range>.01f)
            centres+=samples[1]
        }
        assertEquals("Each palette has its own background",AppearanceStyle.entries.size,centres.distinct().size)
    }
}
