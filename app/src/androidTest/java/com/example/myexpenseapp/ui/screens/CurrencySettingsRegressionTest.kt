package com.example.myexpenseapp.ui.screens

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.MINIMUM_BASE_AMOUNT_MESSAGE
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class CurrencySettingsRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val fixtureContext get()=InstrumentationRegistry.getInstrumentation().context
    private lateinit var prefs: SharedPreferences
    private val previous=mutableMapOf<String,String?>()
    private val keys=listOf("selected_currency_code","exchange_rates_myr_base","exchange_rates_date","selected_language")
    private val quotes="""{"MYR":1,"USD":0.24295,"SGD":0.31353,"EUR":0.22189,"GBP":0.18559,"JPY":38.708,"CNY":1.6196,"IDR":4439.24,"AUD":0.36728,"THB":8.2622}"""

    @Before fun setup() {compose.runOnUiThread {
        prefs=fixtureContext.getSharedPreferences("expense_app_settings",Context.MODE_PRIVATE)
        keys.forEach {previous[it]=prefs.getString(it,null)}
        seed()
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    private fun seed(rates: String=quotes) {
        prefs.edit().putString("selected_currency_code","MYR")
            .putString("exchange_rates_myr_base",rates).putString("exchange_rates_date","2026-11-25")
            .putString("selected_language","en").commit()
        AppSettings.init(fixtureContext)
    }
    @After fun restore() {compose.runOnUiThread {
        val edit=prefs.edit()
        previous.forEach {(key,value)->if(value==null)edit.remove(key) else edit.putString(key,value)}
        edit.commit()
        AppSettings.init(compose.activity)
    }}

    @Test fun everyCurrencyScrollsAboveThePinnedDoneButtonAtNormalAndLargeText() {
        var selected by mutableStateOf("MYR")
        var scale by mutableFloatStateOf(1f)
        var style by mutableStateOf(AppearanceStyle.CREAM)
        var done=0
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,scale)) {
                MyExpenseAppTheme(appearance=style) {AppFeedbackProvider {
                    MooOnCurrencyDialog({done++},{selected=it.code},selectedCode=selected,
                        modifier=Modifier.width(320.dp).heightIn(max=480.dp))
                }}
            }
        }
        for(font in listOf(1f,1.6f)) {
            compose.runOnIdle {scale=font;style=if(font==1f)AppearanceStyle.CREAM else AppearanceStyle.GOLD}
            val footer=compose.onNodeWithTag("currency-done").fetchSemanticsNode().boundsInRoot
            AppSettings.SUPPORTED_CURRENCIES.forEach {currency->
                val row=compose.onNodeWithTag("currency-option-"+currency.code)
                row.performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
                val bounds=row.fetchSemanticsNode().boundsInRoot
                assertTrue(currency.code+" must be fully above Done",bounds.bottom<=footer.top)
                assertEquals(footer,compose.onNodeWithTag("currency-done").fetchSemanticsNode().boundsInRoot)
            }
        }
        compose.onNodeWithTag("currency-done").assertIsDisplayed().performClick()
        compose.runOnIdle {assertEquals(1,done);assertEquals("THB",selected)}
    }

    @Test fun selectingCurrencyRefreshesTheNumericBalanceAndSurvivesSettingsReload() {
        var picker by mutableStateOf(false)
        compose.setContent {MyExpenseAppTheme {AppFeedbackProvider {
            Column(Modifier.width(320.dp)) {
                ProfileMoneySummary(100.0,0.0,true,false,{},{})
                WalletCardCarousel(-991,listOf(Wallet(-992,-991,"Currency fixture",100.0)),
                    -992,100.0,0.0,0.0,{}, {}, {},balanceOnly=true)
                Text(AppSettings.currentCurrency.code,Modifier.testTag("saved-currency"))
                Button(onClick={picker=true},modifier=Modifier.testTag("open-currency")) {Text("Currency")}
            }
            if(picker)MooOnCurrencyDialog({picker=false},{currency->
                AppSettings.setCurrency(fixtureContext,currency.code);picker=false
            })
        }}}
        compose.onNodeWithTag("profile-summary-amount",true).assertTextEquals("RM 100.00")
        for((code,expected) in listOf("USD" to "$ 24.30","SGD" to "S$ 31.35","MYR" to "RM 100.00")) {
            compose.onNodeWithTag("open-currency").performClick()
            compose.onNodeWithTag("currency-option-"+code).performScrollTo().performClick()
            compose.onNodeWithTag("profile-summary-amount",true).assertTextEquals(expected)
            compose.onNodeWithTag("wallet-balance-amount",true).assertTextEquals(expected)
            compose.runOnIdle {
                assertEquals(code,prefs.getString("selected_currency_code",null))
                AppSettings.init(fixtureContext)
                assertEquals(code,AppSettings.currentCurrency.code)
            }
            compose.onNodeWithTag("saved-currency").assertTextEquals(code)
        }
    }

    @Test fun unavailableRatesAreDisabledAndCurrencyNamesFollowTheAppLanguage() {
        compose.runOnIdle {seed("""{"MYR":1}""")}
        compose.setContent {MyExpenseAppTheme {AppFeedbackProvider {MooOnCurrencyDialog({},{})}}}
        compose.onNodeWithTag("currency-option-MYR").assertIsEnabled()
        compose.onNodeWithTag("currency-option-USD").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle {
            AppSettings.setCurrency(fixtureContext,"USD")
            assertEquals("MYR",AppSettings.currentCurrency.code)
            assertThrows(IllegalArgumentException::class.java) {AppSettings.convertToBaseMoney(10.0,"USD")}
            AppSettings.setLanguage(fixtureContext,"zh")
        }
        compose.onNodeWithText("选择货币").assertIsDisplayed()
        compose.onNodeWithText("美元",true).assertIsDisplayed()
        compose.onNodeWithText("US Dollar",true).assertDoesNotExist()
        compose.onNodeWithTag("currency-option-THB").performScrollTo().assertIsNotEnabled().assertIsDisplayed()
        compose.onNodeWithTag("currency-done").assertIsDisplayed()
    }

    @Test fun foreignEntryKeepsCalculationPrecisionUntilItBecomesLedgerMoney() {
        compose.runOnIdle {
            assertEquals(10.0/0.24295,AppSettings.convertToBaseCurrency(10.0,"USD"),0.0)
            assertEquals(41.16,AppSettings.convertToBaseMoney(10.0,"USD"),0.0)
            assertEquals(2.25,AppSettings.convertToBaseMoney(10000.0,"IDR"),0.0)
            // This fits a four-cent wallet after rounding; raw FX would incorrectly warn.
            assertEquals(0.04,AppSettings.convertToBaseMoney(0.01,"USD"),0.0)
            val failure=assertThrows(IllegalArgumentException::class.java) {AppSettings.convertToBaseMoney(1.0,"IDR")}
            assertEquals(MINIMUM_BASE_AMOUNT_MESSAGE,failure.message)
        }
    }
}
