package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.CategoryType
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*

class CategoryNameRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val categories=listOf(Category(1,null,"Bills"),
        Category(2,null,"Salary",type=CategoryType.INCOME),Category(3,7,"Pets"))

    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}

    @Test fun defaultNamesAndTheirTranslationsShowALocalizedErrorAtLargeText() {
        var name by mutableStateOf("")
        compose.setContent {MyExpenseAppTheme {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                Column(Modifier.width(320.dp).padding(16.dp)) {
                    CategoryNameField(name,{name=it},categories,7,CategoryType.EXPENSE)
                }
            }
        }}
        for(language in listOf("en","zh")) {
            compose.runOnUiThread {AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,language)}
            for(duplicate in listOf("Bills"," bills ","账单","帳單")) {
                compose.onNodeWithTag("category-name").performTextReplacement(duplicate)
                compose.onNodeWithTag("category-name-error",useUnmergedTree=true).assertIsDisplayed().assertTextEquals(
                    if(language=="en")"A category with this name already exists for this type. Choose another name."
                    else "该类型已存在同名分类，请换一个名称。")
            }
            compose.onNodeWithTag("category-name").performTextReplacement("School")
            compose.onNodeWithTag("category-name-error",useUnmergedTree=true).assertDoesNotExist()
            compose.onNodeWithTag("category-name").assertTextContains("School")
        }
    }

    @Test fun nameAvailabilityTracksIncomeAndExpenseTypes() {
        var type by mutableStateOf(CategoryType.EXPENSE)
        var name by mutableStateOf("Bills")
        compose.setContent {MyExpenseAppTheme {
            CategoryNameField(name,{name=it},categories,7,type)
        }}
        compose.onNodeWithTag("category-name-error",useUnmergedTree=true).assertExists()
        compose.runOnIdle {type=CategoryType.INCOME}
        compose.onNodeWithTag("category-name-error",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("category-name").performTextReplacement("薪水")
        compose.onNodeWithTag("category-name-error",useUnmergedTree=true).assertExists()
        compose.runOnIdle {type=CategoryType.EXPENSE}
        compose.onNodeWithTag("category-name-error",useUnmergedTree=true).assertDoesNotExist()
    }

    @Test fun editingKeepsItsOwnNameAndRejectsAnotherCategoryName() {
        var name by mutableStateOf("Pets")
        compose.setContent {MyExpenseAppTheme {
            CategoryNameField(name,{name=it},categories,7,CategoryType.EXPENSE,editingId=3)
        }}
        compose.onNodeWithTag("category-name-error",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("category-name").performTextReplacement("BILLS")
        compose.onNodeWithTag("category-name-error",useUnmergedTree=true).assertExists()
        compose.onNodeWithTag("category-name").performTextReplacement(" pets ")
        compose.onNodeWithTag("category-name-error",useUnmergedTree=true).assertDoesNotExist()
    }
}
