package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class SectionHeaderRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}

    private fun checkHeading(title: String): TextLayoutResult {
        val heading=compose.onNodeWithTag("section-heading-"+title,true)
        val layouts=mutableListOf<TextLayoutResult>()
        heading.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layouts)}
        val layout=layouts.single()
        assertFalse(title+" must show all its words",layout.hasVisualOverflow)
        val bounds=heading.fetchSemanticsNode().boundsInRoot
        val art=compose.onNodeWithTag("section-flourish-"+title,true).fetchSemanticsNode().boundsInRoot
        val lastInk=bounds.left+(0 until layout.lineCount).maxOf {layout.getLineRight(it)}
        val density=compose.activity.resources.displayMetrics.density
        val gap=(art.left-lastInk)/density
        assertTrue(title+" decoration gap was "+gap+" dp",gap in 5f..9f)
        assertEquals(FontWeight.ExtraBold,layout.layoutInput.style.fontWeight)
        return layout
    }

    @Test fun everyDecoratedHeadingKeepsItsArtworkBesideTheActualTextAtBothFontSizes() {
        val headings=listOf("Quick access" to null,"Recent Activity" to "View all",
            "Budgets" to "Add","Savings goals" to "Add","Income & expense records" to "Add record",
            "Income & Spending Trend" to null,"快捷功能" to null,"预算" to "添加")
        var sample by mutableStateOf<Pair<String,String?>>(headings.first())
        var fontScale by mutableFloatStateOf(1f)
        var style by mutableStateOf(AppearanceStyle.CREAM)
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,fontScale)) {
                MyExpenseAppTheme(appearance=style) {
                    Box(Modifier.width(320.dp).padding(16.dp)) {SectionHeader(sample.first,sample.second,{})}
                }
            }
        }
        for(palette in listOf(AppearanceStyle.CREAM,AppearanceStyle.GOLD))
            for(font in listOf(1f,1.6f))for(next in headings) {
                compose.runOnIdle {style=palette;fontScale=font;sample=next}
                checkHeading(next.first)
            }
    }

    @Test fun categoryHeadingUsesTheSameTypeAndArtworkWhileKeepingItsLimitInBothLanguages() {
        var count by mutableIntStateOf(5)
        var fontScale by mutableFloatStateOf(1f)
        var adds=0
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,fontScale)) {
                MyExpenseAppTheme(appearance=AppearanceStyle.GOLD) {
                    Box(Modifier.width(320.dp).padding(16.dp)) {CategorySectionHeader(count,8,{adds++})}
                }
            }
        }
        val testContext=InstrumentationRegistry.getInstrumentation().context
        for(language in listOf("en","zh"))for(font in listOf(1f,1.6f)) {
            compose.runOnIdle {AppSettings.setLanguage(testContext,language);count=5;fontScale=font}
            val title=if(language=="en")"Categories" else "分类"
            val add=if(language=="en")"Add" else "添加"
            compose.onNodeWithTag("section-heading-"+title,true).assertTextEquals(title+" 5/8")
            checkHeading(title)
            compose.onNodeWithText(add).assertIsEnabled().performClick()
            compose.runOnIdle {count=8}
            compose.onNodeWithTag("section-heading-"+title,true).assertTextEquals(title+" 8/8")
            compose.onNodeWithText(add).assertIsNotEnabled()
        }
        compose.runOnIdle {assertEquals(4,adds)}
    }
}
