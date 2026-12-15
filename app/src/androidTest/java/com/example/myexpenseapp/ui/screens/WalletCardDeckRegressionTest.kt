package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalletCardDeckRegressionTest {
    @org.junit.After fun restoreUiTestSettings() {
        compose.runOnUiThread { restoreUiTestLanguage(compose.activity) }
    }
    @org.junit.Before fun prepareUiTestSettings() {
        compose.runOnUiThread { prepareEnglishUiTest(compose.activity) }
    }

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val wallets = listOf(
        Wallet(11, 0, "Everyday", balance = 500.0, isDefault = true),
        Wallet(12, 0, "Travel", balance = 240.0, color = "#168AAD"),
        Wallet(13, 0, "Savings", balance = 900.0, color = "#2E9D72")
    )

    @Test
    fun movingTheFrontCardRevealsTheNextWalletAndCyclesWithoutTriggeringActions() {
        val restoration = StateRestorationTester(compose)
        var selected by mutableStateOf<Long?>(11)
        var actionCount = 0
        restoration.setContent {
            MyExpenseAppTheme {
                WalletCardCarousel(
                    userId = 0, wallets = wallets, selectedWalletId = selected,
                    totalMoney = 1640.0, savingsTotal = 0.0, totalSpent = 50.0,
                    onWalletSelected = { selected = it.id },
                    onAddExpense = { actionCount++ }, onCardSettings = { actionCount++ }
                )
            }
        }
        compose.onNodeWithText("Everyday").assertExists()
        compose.onNodeWithText("Travel").assertDoesNotExist()
        compose.onNodeWithText("Total money").assertExists()

        compose.onNodeWithTag("wallet-deck").performTouchInput { swipeLeft(durationMillis = 450) }
        compose.waitUntil(5_000) { selected == 12L }
        compose.onNodeWithText("Travel").assertExists()
        compose.onNodeWithText("Everyday").assertDoesNotExist()
        compose.onNodeWithText("Add expense").assertIsEnabled()

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Travel").assertExists()
        compose.onNodeWithTag("wallet-deck").performTouchInput { swipeRight(durationMillis = 450) }
        compose.waitUntil(5_000) { selected == 13L }
        compose.onNodeWithText("Savings").assertExists()
        compose.onNodeWithText("Add expense").assertIsEnabled()

        compose.onNodeWithTag("wallet-deck").performTouchInput { swipeLeft(durationMillis = 450) }
        compose.waitUntil(5_000) { selected == 11L }
        compose.onNodeWithText("Everyday").assertExists()
        compose.runOnIdle { assertEquals(0, actionCount) }
    }

    @Test
    fun revealedCardKeepsItsButtonColorAndSettingsTargetDuringTheHandoff() {
        var selected by mutableStateOf<Long?>(11)
        var settingsWallet: Long? = null
        var expensesAdded = 0
        compose.setContent {
            MyExpenseAppTheme {
                WalletCardCarousel(
                    userId = 0, wallets = wallets, selectedWalletId = selected,
                    totalMoney = 1640.0, savingsTotal = 0.0, totalSpent = 0.0,
                    onWalletSelected = { selected = it.id },
                    onAddExpense = { expensesAdded++ }, onCardSettings = { settingsWallet = it.id }
                )
            }
        }
        compose.onNodeWithTag("wallet-deck").performTouchInput {
            down(center)
            moveTo(Offset(center.x - width * 1.2f, center.y), delayMillis = 400)
        }
        // A rear card keeps the same themed action treatment while becoming active.
        val revealed = compose.onNodeWithTag("wallet-deck").captureToImage().toPixelMap()
        val buttonColor = revealed[(revealed.width * .15f).toInt(), (revealed.height * .84f).toInt()]
        assertTrue("The themed rear action must not flash an opaque white fill: $buttonColor",
            buttonColor.red < .9f || buttonColor.green < .9f || buttonColor.blue < .9f)

        compose.onNodeWithTag("wallet-deck").performTouchInput { up() }
        compose.waitUntil(5_000) { selected == 12L }
        val active = compose.onNodeWithTag("wallet-deck").captureToImage().toPixelMap()
        val activeColor = active[(active.width * .15f).toInt(), (active.height * .84f).toInt()]
        assertTrue("Activating a card must not change its button fill",
            kotlin.math.abs(buttonColor.red - activeColor.red) < .1f &&
                kotlin.math.abs(buttonColor.green - activeColor.green) < .1f &&
                kotlin.math.abs(buttonColor.blue - activeColor.blue) < .1f)
        compose.onNodeWithText("Card settings").performTouchInput { click() }
        compose.runOnIdle { assertEquals(12L, settingsWallet) }
        compose.onNodeWithText("Add expense").performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, expensesAdded) }
        compose.onNodeWithContentDescription("Next wallet").assertDoesNotExist()
    }

    @Test
    fun changingOrRemovingTheSelectedWalletKeepsTheFrontCardValid() {
        var available by mutableStateOf(wallets)
        var requested by mutableStateOf<Long?>(12)
        var selected: Long? = null
        compose.setContent {
            MyExpenseAppTheme {
                Column(Modifier.fillMaxWidth()) {
                    WalletCardCarousel(
                        userId = 0, wallets = available, selectedWalletId = requested,
                        totalMoney = 0.0, savingsTotal = 0.0, totalSpent = 0.0,
                        onWalletSelected = { selected = it.id },
                        onAddExpense = {}, onCardSettings = {}, balanceOnly = true
                    )
                }
            }
        }
        compose.onNodeWithText("Travel").assertExists()
        compose.runOnIdle { requested = 13 }
        compose.onNodeWithText("Savings").assertExists()
        compose.runOnIdle { available = available.filterNot { it.id == 13L } }
        compose.onNodeWithText("Everyday").assertExists()
        compose.runOnIdle { assertEquals(11L, selected) }
        compose.runOnIdle { available = listOf(wallets.first()) }
        compose.onNodeWithContentDescription("Next wallet").assertDoesNotExist()
        compose.onNodeWithTag("wallet-deck").performTouchInput { swipeLeft(durationMillis = 450) }
        compose.onNodeWithText("Everyday").assertExists()
    }
}
