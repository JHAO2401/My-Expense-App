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
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class GroupSplitRemovalRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val owner=AppUser(-88601,"","","Owner")
    private val friend=AppUser(-88602,"","","Mei")
    private val group=Group(-88603,"Apartment Friends",owner.id)
    @Before fun setup(){compose.runOnUiThread{
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore(){compose.runOnUiThread{restoreUiTestLanguage(compose.activity)}}
    private fun body(content:@Composable ()->Unit){
        compose.setContent{MyExpenseAppTheme(appearance=AppearanceStyle.COCOA){AppFeedbackProvider{
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)){
                Box(Modifier.width(320.dp).fillMaxHeight()){content()}
            }
        }}}
    }
    @Test fun memberBalanceBlocksRemovalInBothLanguagesAndZeroBalanceRestoresIt(){
        var check by mutableStateOf(GroupRemovalCheck.BLOCKED)
        var removed=0
        body{RemoveGroupMemberDialog(friend,false,check,onDismiss={},onRemove={removed++})}
        for(language in listOf("en","zh")){
            compose.runOnUiThread{AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,language)}
            compose.onNodeWithTag("member-balance-blocked").performScrollTo().assertTextEquals(groupMemberBalanceMessage())
            compose.onNodeWithTag("confirm-remove-group-member").assertIsDisplayed().assertIsNotEnabled().performClick()
            compose.runOnIdle{assertEquals(0,removed)}
        }
        compose.runOnIdle{check=GroupRemovalCheck.READY}
        compose.onNodeWithTag("confirm-remove-group-member").assertIsEnabled()
        compose.runOnIdle{check=GroupRemovalCheck.BLOCKED}
        compose.onNodeWithTag("confirm-remove-group-member").assertIsNotEnabled()
        compose.runOnIdle{assertEquals(0,removed);check=GroupRemovalCheck.READY}
        compose.onNodeWithTag("confirm-remove-group-member").performClick()
        compose.runOnIdle{assertEquals(1,removed)}
    }
    @Test fun memberRemovalWaitsForAValidCheckAndRetryCanRecover(){
        var check by mutableStateOf(GroupRemovalCheck.CHECKING)
        var busy by mutableStateOf(false)
        var retries=0
        var removed=0
        var dismissed=0
        body{RemoveGroupMemberDialog(friend,busy,check,onDismiss={dismissed++},onRemove={removed++},
            onRetry={retries++;check=GroupRemovalCheck.CHECKING})}
        compose.onNodeWithTag("member-balance-checking").assertExists()
        compose.onNodeWithTag("confirm-remove-group-member").assertIsNotEnabled()
        compose.runOnIdle{check=GroupRemovalCheck.FAILED}
        compose.onNodeWithTag("confirm-remove-group-member").assertIsNotEnabled()
        compose.onNodeWithTag("retry-member-balance-check").performScrollTo().performClick()
        compose.runOnIdle{assertEquals(1,retries);assertEquals(0,removed);check=GroupRemovalCheck.READY;busy=true}
        compose.onNodeWithTag("confirm-remove-group-member").assertIsNotEnabled()
        compose.onNodeWithTag("social-dialog-cancel").assertIsNotEnabled()
        compose.runOnIdle{busy=false}
        compose.onNodeWithTag("social-dialog-cancel").performClick()
        compose.runOnIdle{assertEquals(0,removed);assertEquals(1,dismissed)}
    }
    @Test fun activeSplitBlocksOwnerTransferInBothLanguagesAndReadyStateRestoresIt(){
        var check by mutableStateOf(GroupRemovalCheck.BLOCKED)
        var calls=0
        var successor:Long?=null
        body{LeaveGroupDialog(owner,group,listOf(owner,friend),false,onDismiss={},
            onLeave={id,deleting->assertFalse(deleting);successor=id;calls++},splitCheck=check)}
        for(language in listOf("en","zh")){
            compose.runOnUiThread{AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,language)}
            compose.onNodeWithTag("group-split-blocked").performScrollTo().assertTextEquals(groupSplitRemovalMessage())
            compose.onNodeWithTag("confirm-leave-group").assertIsDisplayed().assertIsNotEnabled().performClick()
            compose.onNodeWithTag("next-owner-"+friend.id).assertDoesNotExist()
            compose.runOnIdle{assertEquals(0,calls)}
        }
        compose.runOnIdle{check=GroupRemovalCheck.READY}
        compose.onNodeWithTag("next-owner-"+friend.id).performScrollTo().performClick()
        compose.runOnIdle{check=GroupRemovalCheck.BLOCKED}
        compose.onNodeWithTag("confirm-leave-group").assertIsNotEnabled()
        compose.runOnIdle{check=GroupRemovalCheck.READY}
        compose.onNodeWithTag("confirm-leave-group").performClick()
        compose.runOnIdle{assertEquals(1,calls);assertEquals(friend.id,successor)}
    }
    @Test fun deleteRequiresSuccessfulCheckAndFailureOffersRetry(){
        var check by mutableStateOf(GroupRemovalCheck.CHECKING)
        var calls=0
        var retries=0
        body{DeleteGroupDialog(group,false,check,onDismiss={},onDelete={calls++},
            onRetry={retries++;check=GroupRemovalCheck.CHECKING})}
        compose.onNodeWithTag("group-split-checking").assertExists()
        compose.onNodeWithTag("confirm-delete-group").assertIsNotEnabled()
        compose.runOnIdle{check=GroupRemovalCheck.FAILED}
        compose.onNodeWithTag("confirm-delete-group").assertIsNotEnabled()
        compose.onNodeWithTag("retry-group-split-check").performScrollTo().performClick()
        compose.runOnIdle{assertEquals(1,retries);assertEquals(0,calls);check=GroupRemovalCheck.BLOCKED}
        compose.onNodeWithTag("confirm-delete-group").assertIsNotEnabled().performClick()
        compose.runOnIdle{assertEquals(0,calls);check=GroupRemovalCheck.READY}
        compose.onNodeWithTag("confirm-delete-group").assertIsDisplayed().assertIsEnabled().performClick()
        compose.runOnIdle{assertEquals(1,calls)}
    }
    @Test fun memberLeaveAndLastOwnerDeleteLeaveAlsoWaitForCompletion(){
        var check by mutableStateOf(GroupRemovalCheck.BLOCKED)
        var solo by mutableStateOf(false)
        val departures=mutableListOf<Boolean>()
        body{LeaveGroupDialog(if(solo)owner else friend,group,if(solo)listOf(owner)else listOf(owner,friend),
            false,onDismiss={},onLeave={id,deleting->assertNull(id);departures+=deleting},splitCheck=check)}
        compose.onNodeWithTag("confirm-leave-group").assertIsNotEnabled()
        compose.runOnIdle{check=GroupRemovalCheck.READY}
        compose.onNodeWithTag("confirm-leave-group").performClick()
        compose.runOnIdle{assertEquals(listOf(false),departures);solo=true;check=GroupRemovalCheck.BLOCKED}
        compose.onNodeWithTag("confirm-leave-group").assertIsNotEnabled().performClick()
        compose.runOnIdle{assertEquals(1,departures.size);check=GroupRemovalCheck.READY}
        compose.onNodeWithTag("confirm-leave-group").performClick()
        compose.runOnIdle{assertEquals(listOf(false,true),departures)}
    }
}
