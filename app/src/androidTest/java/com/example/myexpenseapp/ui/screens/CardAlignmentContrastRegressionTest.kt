package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.data.remote.PasswordRecoveryService
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.components.MooOnMascot
import com.example.myexpenseapp.ui.components.mooOnBackground
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import com.example.myexpenseapp.ui.theme.mooOnCardPalette
import com.example.myexpenseapp.ui.theme.mooOnPalette
import org.junit.*
import org.junit.Assert.*
import kotlin.math.abs
import kotlin.math.pow

class CardAlignmentContrastRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}

    private fun ink(node: SemanticsNodeInteraction): Color {
        val results=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(results)}
        return results.single().layoutInput.style.color
    }
    private fun contrast(a: Color,b: Color): Double {
        fun luminance(c: Color): Double {
            fun linear(v: Float)=if(v<=.04045f)v/12.92 else ((v+.055)/1.055).pow(2.4)
            return .2126*linear(c.red)+.7152*linear(c.green)+.0722*linear(c.blue)
        }
        val x=luminance(a);val y=luminance(b)
        return (maxOf(x,y)+.05)/(minOf(x,y)+.05)
    }

    @Test fun ordinaryAndTransparentPagesInheritReadableTextInEveryTheme() {
        var style by mutableStateOf(AppearanceStyle.CREAM)
        compose.setContent {MyExpenseAppTheme(appearance=style) {
            Column(Modifier.fillMaxSize().mooOnBackground()) {
                Text("Page body")
                Surface(color=Color.Transparent) {Text("Transparent page")}
                Surface {Text("Panel body")}
                Button(onClick={}) {Text("Primary action")}
                Surface(color=Color.White,contentColor=Color.Black) {Text("Receipt paper")}
            }
        }}
        AppearanceStyle.entries.forEach {next->
            compose.runOnIdle {style=next}
            val p=mooOnPalette(next)
            listOf("Page body","Transparent page","Panel body").forEach {text->
                assertEquals(next.name+" "+text,p.ink,ink(compose.onNodeWithText(text)))
            }
            assertTrue(next.name+" action",contrast(ink(compose.onNodeWithText("Primary action")),p.accent)>=4.5)
            assertEquals(Color.Black,ink(compose.onNodeWithText("Receipt paper")))
        }
    }

    @Test fun resetPasswordInstructionsErrorsAndCompletionStayReadableAcrossThemes() {
        var style by mutableStateOf(AppearanceStyle.CREAM)
        var stage by mutableIntStateOf(0)
        var saves=0;var sends=0
        compose.setContent {MyExpenseAppTheme(appearance=style) {
            AppFeedbackProvider {key(stage) {
                val fake=remember {object: PasswordRecoveryService {
                    override suspend fun send(email: String) {sends++}
                    override suspend fun verify(link: String) {if(stage==2)error("Expired test link")}
                    override suspend fun save(password: String) {assertEquals("Strong1!",password);saves++}
                    override suspend fun close() {}
                }}
                ResetPasswordScreen(onBack={},initialEmail="sample@example.invalid",
                    recoveryLink=if(stage==0)null else "test-link",service=fake)
            }}
        }}
        (0..2).forEach {nextStage->
            compose.runOnIdle {stage=nextStage}
            AppearanceStyle.entries.forEach {next->
                compose.runOnIdle {style=next}
                val p=mooOnPalette(next)
                val heading=ink(compose.onNodeWithTag("reset-password-heading"))
                assertTrue(next.name+" heading on backdrop",contrast(heading,p.backdropGlow)>=4.5)
                val instruction=if(nextStage==1)"Enter your new password." else "We’ll send a link to verify your account."
                assertTrue(next.name+" recovery instructions",
                    contrast(ink(compose.onNodeWithText(instruction)),p.backdropGlow)>=4.5)
                if(nextStage==1)assertTrue(next.name+" password visibility label",
                    contrast(ink(compose.onNodeWithText("Show passwords")),p.backdropGlow)>=4.5)
                if(nextStage==2)assertTrue(next.name+" error",
                    contrast(ink(compose.onNodeWithTag("reset-password-error")),p.backdropGlow)>=4.5)
            }
            if(nextStage==1) {
                compose.onNodeWithTag("reset-new-password").performTextReplacement("Strong1!")
                compose.onNodeWithTag("reset-confirm-password").performTextReplacement("Strong1!")
                compose.onNodeWithTag("reset-password-save").performScrollTo().performClick()
                compose.onNodeWithText("Password reset. Sign in with your new password.").assertIsDisplayed()
                assertTrue(contrast(ink(compose.onNodeWithText("Password reset. Sign in with your new password.")),
                    mooOnPalette(style).backdropGlow)>=4.5)
            }
        }
        compose.runOnIdle {assertEquals(0,sends);assertEquals(1,saves)}
    }

    @Test fun allWalletSpritesUseTheSameVisibleCentreByDefault() {
        var finish by mutableStateOf<String?>(null)
        val finishes=listOf(null,"#3D4248","#168AAD","#B63D52","#2E9D72","#A97832","#68778D","#B56992")
        compose.setContent {MyExpenseAppTheme(appearance=AppearanceStyle.CREAM) {
            Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
                Box(Modifier.background(Color.Magenta)) {
                    MooOnMascot(Modifier.size(144.dp).testTag("card-logo"),
                        palette=mooOnCardPalette(finish,mooOnPalette(AppearanceStyle.CREAM)))
                }
            }
        }}
        finishes.forEach {next->
            compose.runOnIdle {finish=next}
            val pixels=compose.onNodeWithTag("card-logo").captureToImage().toPixelMap()
            var x0=pixels.width;var y0=pixels.height;var x1=-1;var y1=-1
            for(y in 0 until pixels.height)for(x in 0 until pixels.width) {
                val c=pixels[x,y]
                if(abs(c.red-1f)+c.green+abs(c.blue-1f)>.12f) {
                    x0=minOf(x0,x);y0=minOf(y0,y);x1=maxOf(x1,x);y1=maxOf(y1,y)
                }
            }
            assertTrue("Visible mascot "+next,x1>x0 && y1>y0)
            assertEquals("Horizontal centre "+next,pixels.width/2f,(x0+x1+1)/2f,3f)
            assertEquals("Vertical centre "+next,pixels.height/2f,(y0+y1+1)/2f,3f)
            assertTrue("Keep the small illustration size "+next,
                maxOf(x1-x0+1,y1-y0+1)<=pixels.width*.76f)
        }
    }

    @Test fun eyeStaysBesideItsLabelAndClearOfTheCatInEveryCardLayout() {
        var style by mutableStateOf(AppearanceStyle.CREAM)
        var mode by mutableIntStateOf(0)
        var hidden by mutableStateOf(false)
        var spending by mutableStateOf(false)
        compose.setContent {MyExpenseAppTheme(appearance=style) {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,if(mode==4)1.6f else 1f)) {
                Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
                    MooOnWalletFace("A long card name","Total "+if(spending)"spending" else "money",
                        if(hidden)"RM ****" else if(spending)"−RM 61.20" else "RM 38.80",spending,hidden,
                        if(mode==2 || mode==4)151.dp else 244.dp,mode==2 || mode==4,mode!=0,
                        true,-99931,true,{spending=!spending},{hidden=!hidden},{},{},null,
                        modifier=Modifier.width(if(mode==2 || mode==4)240.dp else 344.dp),
                        mediaBackground=if(mode==3)({Box(Modifier.fillMaxSize().background(Color.Gray))})else null)
                }
            }
        }}
        (0..4).forEach {nextMode->
            compose.runOnIdle {mode=nextMode;hidden=false;spending=false}
            var expectedEye: Rect?=null
            var expectedCat: Rect?=null
            AppearanceStyle.entries.forEach {next->
                compose.runOnIdle {style=next}
                val card=compose.onNodeWithTag("wallet-card-surface").fetchSemanticsNode().boundsInRoot
                val eye=compose.onNodeWithTag("wallet-visibility-icon",true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
                val header=compose.onNodeWithTag("wallet-balance-header",true).fetchSemanticsNode().boundsInRoot
                listOf("wallet-balance-label","wallet-balance-amount").forEach {tag->
                    val layouts=mutableListOf<TextLayoutResult>()
                    compose.onNodeWithTag(tag,true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layouts)}
                    val layout=layouts.single()
                    assertFalse(next.name+" "+tag+" fits at mode "+nextMode+
                        ": size="+layout.size+" constraints="+layout.layoutInput.constraints+
                        " font="+layout.layoutInput.style.fontSize+" widthOverflow="+layout.didOverflowWidth+
                        " heightOverflow="+layout.didOverflowHeight,layout.hasVisualOverflow)
                }
                assertTrue(next.name+" eye inside card",card.contains(eye.center))
                assertTrue(next.name+" eye inside its header",header.contains(eye.center))
                val label=compose.onNodeWithTag("wallet-balance-label",true).fetchSemanticsNode().boundsInRoot
                val gap=eye.left-label.right
                val maxGap=compose.activity.resources.displayMetrics.density*12f
                assertTrue(next.name+" eye must sit next to the label: "+gap,gap>=-1f && gap<=maxGap)
                expectedEye?.let {assertEquals(it,eye)}
                expectedEye=eye
                if(nextMode!=3) {
                    val cat=compose.onNodeWithTag("wallet-card-mascot",true).fetchSemanticsNode().boundsInRoot
                    assertTrue(next.name+" eye clear of illustration",eye.right<cat.left)
                    expectedCat?.let {assertEquals(it,cat)}
                    expectedCat=cat
                }
                compose.onNodeWithTag("wallet-visibility-toggle",true).performClick()
                compose.onNodeWithTag("wallet-balance-amount",true).assertTextContains(if(hidden)"****" else "38.80",substring=true)
                val toggled=compose.onNodeWithTag("wallet-visibility-icon",true).fetchSemanticsNode().boundsInRoot
                assertEquals(eye,toggled)
                compose.runOnIdle {spending=!spending}
                val spendingEye=compose.onNodeWithTag("wallet-visibility-icon",true).fetchSemanticsNode().boundsInRoot
                val spendingLabel=compose.onNodeWithTag("wallet-balance-label",true).fetchSemanticsNode().boundsInRoot
                assertTrue(next.name+" updated label keeps its eye close",
                    spendingEye.left-spendingLabel.right in -1f..maxGap)
                val updatedLayouts=mutableListOf<TextLayoutResult>()
                compose.onNodeWithTag("wallet-balance-label",true)
                    .performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(updatedLayouts)}
                assertFalse(next.name+" spending label fits",updatedLayouts.single().hasVisualOverflow)
                compose.runOnIdle {hidden=false;spending=false}
            }
        }
    }
}
