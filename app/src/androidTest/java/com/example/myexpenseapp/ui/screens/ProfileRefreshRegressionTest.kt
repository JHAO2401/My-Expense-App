package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Movie
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.view.View
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.R
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.*
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class ProfileRefreshRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val layouts=mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layouts)}
        return layouts.single()
    }

    @Test fun addRecordStaysBesideTheHeadingOnNarrowScreensInBothLanguages() {
        var scale by mutableFloatStateOf(1f)
        var chinese by mutableStateOf(false)
        var adds=0
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,scale)) {
                MyExpenseAppTheme(appearance=AppearanceStyle.COCOA) {
                    Box(Modifier.width(320.dp).padding(16.dp)) {
                        SectionHeader(if(chinese)"收支记录" else "Income & expense records",
                            if(chinese)"添加记录" else "Add record",{adds++})
                    }
                }
            }
        }
        for(language in listOf(false,true)) for(font in listOf(1f,1.6f)) {
            compose.runOnIdle {chinese=language;scale=font}
            val title=compose.onNodeWithText(if(language)"收支记录" else "Income & expense records",true)
            val action=compose.onNodeWithText(if(language)"添加记录" else "Add record",true)
            val heading=title.fetchSemanticsNode().boundsInRoot
            val button=action.fetchSemanticsNode().boundsInRoot
            assertTrue("Action stays to the right of the heading",button.left>=heading.right)
            assertTrue("Action must share the heading row",button.center.y in heading.top..heading.bottom)
            val measured=title.layout()
            assertFalse("Heading chinese=$language scale=$font bounds=$heading font="+measured.layoutInput.style.fontSize+
                " lines="+measured.lineCount+" widthOverflow="+measured.didOverflowWidth+" heightOverflow="+measured.didOverflowHeight,
                measured.hasVisualOverflow)
            if(font==1f)assertEquals(1,title.layout().lineCount)
            assertEquals(1,action.layout().lineCount)
            action.performClick()
        }
        compose.runOnIdle {assertEquals(4,adds)}
    }

    @Test fun moneyPanelsKeepTheirSelectionVisibilityAndArtworkAcrossEveryTheme() {
        var appearance by mutableStateOf(AppearanceStyle.CREAM)
        var balance by mutableStateOf(false)
        var hidden by mutableStateOf(false)
        var money by mutableDoubleStateOf(120.0)
        var changes=0
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                MyExpenseAppTheme(appearance=appearance) {
                    Box(Modifier.width(320.dp).padding(16.dp)) {
                        ProfileMoneySummary(money,61.20,balance,hidden,{balance=it;changes++},{hidden=!hidden})
                    }
                }
            }
        }
        AppearanceStyle.entries.forEach {style->
            compose.runOnIdle {appearance=style;balance=false;hidden=false}
            compose.onNodeWithTag("profile-summary-spending").assertIsSelected()
            compose.onNodeWithTag("profile-summary-art-spending",true).assertExists()
            val amount=compose.onNodeWithTag("profile-summary-amount",true)
            amount.assertTextEquals("−"+AppSettings.formatAmount(61.20))
            val expenseLayout=amount.layout()
            assertFalse(expenseLayout.hasVisualOverflow)
            val foreground=expenseLayout.layoutInput.style.color.luminance()
            val background=com.example.myexpenseapp.ui.theme.mooOnPalette(style).hero.luminance()
            val contrast=(maxOf(foreground,background)+.05f)/(minOf(foreground,background)+.05f)
            assertTrue("Expense ink must suit its actual panel in "+style.name,contrast>=4.5f)
            compose.onNodeWithTag("profile-summary-balance").performClick()
            compose.onNodeWithTag("profile-summary-balance").assertIsSelected()
            compose.onNodeWithTag("profile-summary-art-balance",true).assertExists()
            amount.assertTextEquals(AppSettings.formatAmount(120.0))
            assertFalse(amount.layout().hasVisualOverflow)
            val calls=changes
            compose.onNodeWithTag("profile-summary-visibility").performClick()
            amount.assertTextContains("****",substring=true)
            compose.runOnIdle {assertTrue(balance);assertEquals(calls,changes)}
        }
        compose.runOnIdle {money=-7.7;hidden=false}
        compose.onNodeWithTag("profile-summary-label",true).assertTextEquals("Amount owed")
        compose.onNodeWithTag("profile-summary-amount",true).assertTextEquals(AppSettings.formatAmount(7.7))
    }

    @Test fun themedAvatarFrameKeepsThePhotoSlotAndCameraInsideTheClickableFrame() {
        var appearance by mutableStateOf(AppearanceStyle.CREAM)
        var opens=0
        compose.setContent {MyExpenseAppTheme(appearance=appearance) {
            MooOnAvatarFrame({opens++}) {Text("Custom avatar")}
        }}
        var previous: androidx.compose.ui.geometry.Rect?=null
        AppearanceStyle.entries.forEach {style->
            compose.runOnIdle {appearance=style}
            val frame=compose.onNodeWithTag("profile-avatar-frame").fetchSemanticsNode().boundsInRoot
            val camera=compose.onNodeWithTag("profile-avatar-camera",true).fetchSemanticsNode().boundsInRoot
            val slot=compose.onNodeWithTag("profile-avatar-content",true).fetchSemanticsNode().boundsInRoot
            assertTrue(frame.contains(camera.center))
            assertTrue(frame.contains(slot.topLeft))
            assertTrue(frame.contains(slot.bottomRight))
            previous?.let {assertEquals(it,slot)}
            previous=slot
            compose.onNodeWithText("Custom avatar",true).assertExists()
            compose.onNodeWithTag("profile-avatar-frame").performClick()
        }
        compose.runOnIdle {assertEquals(AppearanceStyle.entries.size,opens)}
    }

    @Test fun visiblePresetStaysAtTheRingCentreInBothAvatarSizesAndEveryPalette() {
        var appearance by mutableStateOf(AppearanceStyle.CREAM)
        var compact by mutableStateOf(false)
        var fontScale by mutableFloatStateOf(1f)
        var opens=0
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,fontScale)) {
                MyExpenseAppTheme(appearance=appearance) {
                    MooOnAvatarFrame({opens++},compact=compact) {
                        MooOnAvatarPreset("🐱",size=if(compact)26.dp else 46.dp)
                    }
                }
            }
        }
        val previous=mutableMapOf<Boolean,androidx.compose.ui.geometry.Rect>()
        AppearanceStyle.entries.forEach {style->
            listOf(false,true).forEach {small->
                listOf(1f,1.6f).forEach {scale->
                    compose.runOnIdle {appearance=style;compact=small;fontScale=scale}
                    val prefix=if(small)"home-avatar" else "profile-avatar"
                    val ring=compose.onNodeWithTag(prefix+"-ring",true).fetchSemanticsNode().boundsInRoot
                    val preset=compose.onNodeWithTag("avatar-preset",true).fetchSemanticsNode().boundsInRoot
                    assertEquals("Horizontal visible centre in "+style.name,ring.center.x,preset.center.x,.5f)
                    assertEquals("Vertical visible centre in "+style.name,ring.center.y,preset.center.y,.5f)
                    previous[small]?.let {assertEquals(it,preset)}
                    previous[small]=preset
                    compose.onNodeWithTag(prefix+"-frame").performClick()
                }
            }
        }
        compose.runOnIdle {assertEquals(AppearanceStyle.entries.size*4,opens)}
    }

    @Test fun logoutIconUsesReadableDestructiveColoursInEveryTheme() {
        var appearance by mutableStateOf(AppearanceStyle.CREAM)
        var calls=0
        compose.setContent {MyExpenseAppTheme(appearance=appearance) {
            Box(Modifier.width(320.dp).testTag("logout-fixture")) {
                SettingsRowItem("Log Out",ExpenseIcon.Logout,
                    androidx.compose.material3.MaterialTheme.colorScheme.error,
                    com.example.myexpenseapp.ui.theme.ExpenseRedSoft,isDestructive=true,onClick={calls++})
            }
        }}
        AppearanceStyle.entries.forEach {style->
            compose.runOnIdle {appearance=style}
            val pixels=compose.onNodeWithTag("logout-fixture").captureToImage().toPixelMap()
            val colours=com.example.myexpenseapp.ui.theme.mooOnPalette(style).scheme()
            val expected=colours.onErrorContainer
            val fill=colours.errorContainer
            val contrast=(maxOf(expected.luminance(),fill.luminance())+.05f)/
                (minOf(expected.luminance(),fill.luminance())+.05f)
            assertTrue("Logout icon contrast in "+style.name,contrast>=4.5f)
            val scale=compose.activity.resources.displayMetrics.density
            var visibleInk=0
            for(y in (12*scale).toInt() until (52*scale).toInt())
                for(x in (12*scale).toInt() until (52*scale).toInt()) {
                    val actual=pixels[x,y]
                    if(kotlin.math.abs(actual.red-expected.red)<.035f &&
                        kotlin.math.abs(actual.green-expected.green)<.035f &&
                        kotlin.math.abs(actual.blue-expected.blue)<.035f)visibleInk++
                }
            assertTrue("The rendered logout arrow must use its contrasting ink in "+style.name,visibleInk>10)
        }
        // Check the resting colours before a click introduces the animated press ripple.
        compose.onNodeWithText("Log Out").performClick()
        compose.runOnIdle {assertEquals(1,calls)}
    }

    @Suppress("DEPRECATION")
    @Test fun suppliedGifHasMovingTransparentFramesAndPlaybackStopsWhenRemoved() {
        val resources=compose.activity.resources
        val movie=resources.openRawResource(R.raw.moo_on_loading).use {Movie.decodeStream(it)}
        assertNotNull(movie)
        assertEquals(724,movie.width())
        assertEquals(241,movie.height())
        assertEquals(1080,movie.duration())
        val bitmap=Bitmap.createBitmap(movie.width(),movie.height(),Bitmap.Config.ARGB_8888)
        try {
            val pixels=IntArray(bitmap.width*bitmap.height)
            val frames=(0 until 9).map {frame->
                bitmap.eraseColor(Color.TRANSPARENT)
                movie.setTime(frame*120)
                movie.draw(Canvas(bitmap),0f,0f)
                assertEquals(0,Color.alpha(bitmap.getPixel(0,0)))
                bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
                pixels.contentHashCode()
            }
            assertTrue("Use the moving GIF rather than a static image",frames.distinct().size>1)
        } finally {bitmap.recycle()}
        var visible by mutableStateOf(true)
        compose.setContent {MyExpenseAppTheme(appearance=AppearanceStyle.CREAM) {
            if(visible)MooOnLoadingAnimation(Modifier.width(260.dp))
        }}
        compose.onNodeWithTag("moo-on-loading-animation").assertIsDisplayed()
        if(Build.VERSION.SDK_INT>=28) {
            lateinit var drawable: AnimatedImageDrawable
            compose.runOnIdle {
                val view=compose.activity.window.decorView.findViewWithTag<View>(MOO_ON_LOADING_VIEW_TAG) as ImageView
                drawable=view.drawable as AnimatedImageDrawable
                assertTrue(drawable.isRunning)
                visible=false
            }
            compose.onNodeWithTag("moo-on-loading-animation").assertDoesNotExist()
            compose.runOnIdle {assertFalse(drawable.isRunning)}
        } else {
            compose.runOnIdle {visible=false}
            compose.onNodeWithTag("moo-on-loading-animation").assertDoesNotExist()
        }
    }
}
