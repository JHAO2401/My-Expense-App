package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalletCardSettingsRegressionTest {
    @org.junit.After fun restoreUiTestSettings() {
        compose.runOnUiThread { restoreUiTestLanguage(compose.activity) }
    }
    @org.junit.Before fun prepareUiTestSettings() {
        compose.runOnUiThread { prepareEnglishUiTest(compose.activity) }
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val cards = listOf(
        Wallet(11, 0, "Everyday", balance = 500.0, isDefault = true),
        Wallet(12, 0, "Travel", color = "#168AAD")
    )

    @Test
    fun swipingKeepsEachCardsDraftAndRestoresTheSelectedCardsEditor() {
        var selected by mutableStateOf<Long?>(11)
        var saved: Wallet? = null
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MyExpenseAppTheme {
                WalletCardsContent(
                    userId = 0, wallets = cards, selectedWalletId = selected,
                    savingsTotal = 0.0, adding = false,
                    onWalletSelected = { selected = it.id }, onAddCard = {}, onBack = {},
                    onSave = { saved = it }, onDelete = { error("A card with money must not be deleted") }
                )
            }
        }
        compose.onNodeWithTag("delete-card").assertIsNotEnabled()
        compose.onNodeWithTag("card-name").performTextReplacement("Daily spending")
        compose.onNodeWithTag("wallet-deck").performTouchInput { swipeLeft(durationMillis = 450) }
        compose.waitUntil(5_000) { selected == 12L }
        compose.onNodeWithTag("card-name").assertTextContains("Travel")
        compose.onNodeWithTag("delete-card").assertIsEnabled()
        compose.onNodeWithTag("card-name").performTextReplacement("Trips")
        compose.onNodeWithTag("wallet-deck").performTouchInput { swipeLeft(durationMillis = 450) }
        compose.waitUntil(5_000) { selected == 11L }
        compose.onNodeWithTag("card-name").assertTextContains("Daily spending")

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("card-name").assertTextContains("Daily spending")
        compose.onNodeWithTag("delete-card").assertIsNotEnabled()
        compose.onNodeWithTag("save-card").performScrollTo().performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(11L, saved?.id)
            assertEquals("Daily spending", saved?.name)
            assertEquals(500.0, saved?.balance ?: 0.0, 0.0)
        }
    }

    @Test
    fun defaultCardCanBeUncheckedAndItsStarTracksTheSavedValue() {
        var available by mutableStateOf(cards)
        var selected by mutableStateOf<Long?>(11)
        var saved: Wallet? = null
        compose.setContent {
            MyExpenseAppTheme {
                WalletCardsContent(
                    userId = 0, wallets = available, selectedWalletId = selected,
                    savingsTotal = 0.0, adding = false,
                    onWalletSelected = { selected = it.id }, onAddCard = {}, onBack = {},
                    onSave = { edited ->
                        saved = edited
                        available = available.map { wallet ->
                            if (wallet.id == edited.id) edited
                            else if (edited.isDefault) wallet.copy(isDefault = false) else wallet
                        }
                    },
                    onDelete = {}
                )
            }
        }
        compose.onNodeWithContentDescription("Default card").assertExists()
        compose.onNodeWithTag("default-card-toggle").performScrollTo().assertIsEnabled().assertIsOn()
            .performTouchInput { click() }
        compose.onNodeWithTag("default-card-toggle").assertIsOff()
        compose.onNodeWithTag("save-card").performScrollTo().performTouchInput { click() }
        compose.runOnIdle { assertEquals(false, saved?.isDefault) }
        compose.onNodeWithTag("card-settings-list").performScrollToIndex(0)
        compose.onNodeWithContentDescription("Default card").assertDoesNotExist()

        compose.onNodeWithTag("default-card-toggle").performScrollTo().performTouchInput { click() }
        compose.onNodeWithTag("save-card").performScrollTo().performTouchInput { click() }
        compose.runOnIdle { assertEquals(true, saved?.isDefault) }
        compose.onNodeWithTag("card-settings-list").performScrollToIndex(0)
        compose.onNodeWithContentDescription("Default card").assertExists()
    }

    @Test
    fun newCardKeepsItsChipDuringEditsAndCanSaveWithoutADesign() {
        val restoration = StateRestorationTester(compose)
        var savedColor: String? = null
        var removedPhotos = 0
        restoration.setContent {
            MyExpenseAppTheme {
                WalletCardsContent(
                    userId = 0, wallets = cards, selectedWalletId = null,
                    savingsTotal = 0.0, adding = true,
                    onWalletSelected = {}, onAddCard = {}, onBack = {},
                    onSave = { savedColor = it.color }, onDelete = {},
                    onRemovePhoto = { removedPhotos++ }
                )
            }
        }
        fun chipStyle() = compose.onNodeWithTag("wallet-chip-0", useUnmergedTree = true)
            .fetchSemanticsNode().config[SemanticsProperties.StateDescription]
        val originalChip = chipStyle()
        assertTrue(originalChip in listOf("Gold chip", "Silver chip", "金色芯片", "银色芯片"))
        compose.onNodeWithTag("card-name").performTextReplacement("Holiday")
        listOf("Gold", "Silver", "Rose").forEach { design ->
            compose.onNodeWithTag("card-design-$design").performScrollTo().performTouchInput { click() }
            compose.onNodeWithTag("card-design-$design").assertIsSelected()
            compose.onNodeWithTag("card-settings-list").performScrollToIndex(0)
            assertEquals(originalChip, chipStyle())
            compose.onNodeWithTag("wallet-card-name",useUnmergedTree=true).onChild().assertTextEquals("Holiday")
            val layouts=mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            compose.onNodeWithTag("wallet-balance-amount",useUnmergedTree=true)
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {it(layouts)}
            org.junit.Assert.assertNotEquals("Light card designs need matching dark ink",
                androidx.compose.ui.graphics.Color.White,layouts.single().layoutInput.style.color)
        }
        compose.onNodeWithTag("remove-card-design").performScrollTo().performTouchInput { click() }
        compose.onNodeWithTag("remove-card-design").assertIsSelected()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("remove-card-design").performScrollTo().assertIsSelected()
        compose.onNodeWithTag("card-settings-list").performScrollToIndex(0)
        assertEquals(originalChip, chipStyle())
        compose.onNodeWithTag("save-card").performScrollTo().performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(NO_WALLET_CARD_DESIGN_COLOR, savedColor)
            assertEquals(0, removedPhotos)
        }
    }

    @Test
    fun deletingAnEmptyCardRequiresConfirmationAndSelectsARemainingCard() {
        var available by mutableStateOf(cards)
        var selected by mutableStateOf<Long?>(12)
        var deleted: Long? = null
        compose.setContent {
            MyExpenseAppTheme {
                WalletCardsContent(
                    userId = 0, wallets = available, selectedWalletId = selected,
                    savingsTotal = 0.0, adding = false,
                    onWalletSelected = { selected = it.id }, onAddCard = {}, onBack = {},
                    onSave = {}, onDelete = { card ->
                        deleted = card.id
                        available = available.filterNot { it.id == card.id }
                    }
                )
            }
        }
        compose.onNodeWithTag("delete-card").assertIsDisplayed().performClick()
        compose.onNodeWithTag("moo-on-dialog-mascot").assertIsDisplayed()
        compose.runOnIdle { assertEquals(null, deleted) }
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(null, deleted) }
        compose.onNodeWithTag("delete-card").performClick()
        compose.onNodeWithTag("confirm-delete-card").performTouchInput { click() }
        compose.waitUntil(5_000) { deleted == 12L && selected == 11L }
        compose.onNodeWithTag("card-name").assertTextContains("Everyday")
        compose.onNodeWithTag("delete-card").assertIsNotEnabled()
    }

    @Test fun creatingACardBlocksDuplicateNamesInBothLanguagesAndAllowsAReplacement() {
        val saved=mutableListOf<Wallet>()
        compose.setContent {MyExpenseAppTheme {
            val density=androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density,1.6f)) {
                WalletCardsContent(0,cards,null,0.0,true,{},{},{},onSave={saved+=it},onDelete={})
            }
        }}
        for(language in listOf("en","zh")) {
            compose.runOnUiThread {
                com.example.myexpenseapp.data.preferences.AppSettings.setLanguage(
                    androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context,language)
            }
            val before=saved.size
            for(name in listOf("travel"," TRAVEL ","Travel")) {
                compose.onNodeWithTag("card-name").performScrollTo().performTextReplacement(name)
                compose.onNodeWithTag("save-card").performScrollTo().performClick()
                compose.onNodeWithTag("card-name-error",useUnmergedTree=true).performScrollTo().assertIsDisplayed().assertTextEquals(
                    if(language=="en")"A card with this name already exists. Choose another name." else "这个卡片名称已存在，请换一个名称。")
                compose.runOnIdle {assertEquals(before,saved.size)}
            }
            compose.onNodeWithTag("card-name").performScrollTo().performTextReplacement(" Holiday "+language+" ")
            compose.onNodeWithTag("card-name-error",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("save-card").performScrollTo().performClick()
            compose.waitUntil(5000){saved.size==before+1}
            compose.runOnIdle {assertEquals("Holiday "+language,saved.last().name)}
            compose.onNodeWithTag("delete-card").assertDoesNotExist()
        }
    }

    @Test fun renamingCannotUseAnotherCardNameButCanKeepTheCardsOwnName() {
        var saved: Wallet?=null
        compose.setContent {MyExpenseAppTheme {
            WalletCardsContent(0,cards,12L,0.0,false,{},{},{},onSave={saved=it},onDelete={})
        }}
        compose.onNodeWithTag("card-name").performTextReplacement(" EVERYDAY ")
        compose.onNodeWithTag("save-card").performScrollTo().performClick()
        compose.onNodeWithTag("card-name-error",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        compose.runOnIdle {assertEquals(null,saved)}
        compose.onNodeWithTag("card-name").performScrollTo().performTextReplacement(" travel ")
        compose.onNodeWithTag("card-name-error",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("save-card").performScrollTo().performClick()
        compose.waitUntil(5000){saved!=null}
        compose.runOnIdle {assertEquals(12L,saved?.id);assertEquals("travel",saved?.name)}
    }

    @Test fun aCardIncludingSavingsShowsWhyDeleteIsUnavailable() {
        compose.setContent {MyExpenseAppTheme {
            WalletCardsContent(0,listOf(cards[1].copy(includeSavingsInBalance=true)),12L,100.0,false,
                {},{},{},onSave={},onDelete={error("Savings must remain untouched.")})
        }}
        compose.onNodeWithTag("delete-card").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("Turn off Include savings in total and save before deleting this card.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("confirm-delete-card").assertDoesNotExist()
    }
}

