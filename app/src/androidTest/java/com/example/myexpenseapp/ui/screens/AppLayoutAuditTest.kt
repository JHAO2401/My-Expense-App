package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLayoutAuditTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Before fun windowMatchesTheApp() = compose.runOnUiThread {
        compose.activity.enableEdgeToEdge()
        compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    private fun auditContent(content: @Composable () -> Unit) {
        compose.setContent {
            val current = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(current.density,1.5f)) {
                MyExpenseAppTheme(darkTheme = true) { AppFeedbackProvider {
                    Box(Modifier.width(320.dp).fillMaxHeight().testTag("audit-viewport")) { content() }
                } }
            }
        }
    }
    private fun assertVisibleTextFits() {
        val viewport = compose.onNodeWithTag("audit-viewport").fetchSemanticsNode().boundsInRoot
        val nodes = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()
        compose.runOnIdle {
            for (node in nodes) {
                val bounds = node.boundsInRoot
                if (bounds.width <= 1 || bounds.height <= 1 || bounds.bottom <= viewport.top || bounds.top >= viewport.bottom) continue
                if (node.config.contains(SemanticsProperties.EditableText)) continue
                val layouts = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                for (layout in layouts) {
                    if (layout.layoutInput.overflow == TextOverflow.Ellipsis) continue
                    // A cached paragraph can retain unused horizontal space. Check the rendered lines.
                    // TextLayoutResult rounds its IntSize, so allow one physical pixel.
                    val widestLine = (0 until layout.lineCount).maxOfOrNull { line ->
                        layout.getLineRight(line) - layout.getLineLeft(line)
                    } ?: 0f
                    val widthOverflow = widestLine - layout.size.width
                    val heightOverflow = layout.multiParagraph.height - layout.size.height
                    assertTrue("Text overflows at 320dp / 150% font: ${layout.layoutInput.text.text}; horizontal=$widthOverflow px, vertical=$heightOverflow px",
                        widthOverflow <= 1f && heightOverflow <= 1f && !layout.multiParagraph.didExceedMaxLines)
                }
                assertTrue("Text leaves the viewport: $bounds", bounds.left >= viewport.left - 1 && bounds.right <= viewport.right + 1)
            }
        }
    }
    @Test fun loginFormAndActionsRemainReadableOnSmallScreens() {
        auditContent { LoginScreen(onLogin = { fail("Layout audit must not log in") }) }
        compose.onAllNodesWithText("Sign In", substring = false).onLast().performScrollTo().assertIsDisplayed()
        assertVisibleTextFits()
    }
    @Test fun smartFeatureDescriptionsGrowInsteadOfClippingAtFixedHeight() {
        auditContent { SmartFeaturesScreen(userId = -991122) }
        compose.onNodeWithText("Automatically split expenses with your group.").assertExists()
        assertVisibleTextFits()
    }
    @Test fun walletAmountsAndActionsFitWithLargeAmountsAndLargeFonts() {
        val wallet = Wallet(991122,-991122,"Everyday",balance = 123456789.12,isDefault = true)
        auditContent {
            WalletCardCarousel(userId = -991122, wallets = listOf(wallet), selectedWalletId = wallet.id,
                totalMoney = wallet.balance, savingsTotal = 0.0,totalSpent = 0.0,
                onWalletSelected = {},onAddExpense = {},onCardSettings = {})
        }
        compose.onNodeWithTag("wallet-deck").assertIsDisplayed()
        assertVisibleTextFits()
    }
    @Test fun receiptItemAmountsAndFeeActionsFitAtLargeFontScale() {
        var draft = ReceiptDraft(merchant="Demo shop", subtotal="12345.67",total="12345.67",
            items=listOf(ReceiptLineItem("Bread","1","12345.67", itemCode="A0955")))
        auditContent {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                ReceiptReviewForm(draft,{draft=it},emptyList(),null,{},emptyList(),null,{},-991122,0.0,false,false,{},{})
            }
        }
        compose.onNodeWithContentDescription("Edit item 1").performScrollTo()
        assertVisibleTextFits()
        compose.onNodeWithText("Fees").performScrollTo().assertIsDisplayed()
        assertVisibleTextFits()
    }
    @Test fun longDestructiveActionsUseFullWidthButtonsAndKeepCancelReachable() {
        val owner = AppUser(991122,"","","Owner")
        auditContent {
            LeaveGroupDialog(owner,Group(991122,"Weekend trip",owner.id),listOf(owner),false,onDismiss={},onLeave={_,_->})
        }
        val confirm = compose.onNodeWithTag("confirm-leave-group")
        val cancel = compose.onNodeWithTag("social-dialog-cancel")
        confirm.assertIsDisplayed(); cancel.assertIsDisplayed()
        val first = confirm.getUnclippedBoundsInRoot()
        val second = cancel.getUnclippedBoundsInRoot()
        assertTrue("Long labels should stack instead of being cut off", first.bottom <= second.top)
        assertEquals(first.right.value-first.left.value,second.right.value-second.left.value,1f)
    }
}
