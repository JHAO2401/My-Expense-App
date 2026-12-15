package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.remote.PasswordRecoveryService
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.After
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test

class AccountSecurityRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val user=AppUser(1,"alice@test.invalid","","Alice")
    @Before fun setup() {
        AppSettings.init(compose.activity)
        compose.runOnUiThread {
            // Use test-package preferences so the user's saved language stays untouched.
            AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,"en")
        }
        compose.runOnUiThread {compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)}
    }
    @After fun restoreLanguage() {
        compose.runOnUiThread {AppSettings.init(compose.activity)}
    }
    private fun content(body:@Composable ()->Unit) {
        compose.setContent {MyExpenseAppTheme(darkTheme=true) {AppFeedbackProvider {
            Box(Modifier.fillMaxSize().padding(16.dp)) {body()}
        }}}
    }
    private class Recovery: PasswordRecoveryService {
        var sent=0;var saved=0;var closed=0;var fail=false;var verified=0
        override suspend fun send(email:String) {assertEquals("alice@test.invalid",email);sent++}
        override suspend fun verify(link:String) {assertEquals("verified-test-link",link);verified++}
        override suspend fun save(password:String) {saved++;if(fail)error("offline");assertEquals("Strong1!",password)}
        override suspend fun close() {closed++}
    }
    @Test fun resetBackShowsAnArrowAndReturnsWithoutSendingMail() {
        val api = Recovery()
        var returned = 0
        content { ResetPasswordScreen(onBack = { returned++ }, service = api) }
        val arrow = compose.onNodeWithTag("reset-password-back-arrow", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val label = compose.onNodeWithText("Back", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(arrow.right < label.left)
        compose.onNodeWithTag("reset-password-back").performClick()
        compose.waitUntil(5000) { returned == 1 }
        compose.runOnIdle { assertEquals(0, api.sent); assertEquals(0, api.saved); assertEquals(0, api.closed) }
    }

    @Test fun passwordRequirementsStartCollapsedAndSupportTapAndPull() {
        content {PasswordRequirements(evaluatePassword(""))}
        compose.onNodeWithTag("password-requirements-list").assertDoesNotExist()
        compose.onNodeWithTag("password-requirements-toggle").performClick()
        compose.onNodeWithText("At least 8 characters").assertIsDisplayed()
        compose.onNodeWithTag("password-requirements-toggle").performTouchInput {swipeUp()}
        compose.onNodeWithTag("password-requirements-list").assertDoesNotExist()
        compose.onNodeWithTag("password-requirements-toggle").performTouchInput {swipeDown()}
        compose.onNodeWithText("1 number (0–9)").assertIsDisplayed()
    }
    @Test fun invalidRecoveryLinkCannotChangePasswordOrSignOutAnExistingSession() {
        var closed=0;var back=false
        val api=object:PasswordRecoveryService {
            override suspend fun send(email:String) {error("Not requested")}
            override suspend fun verify(link:String) {error("Expired")}
            override suspend fun save(password:String) {error("Must not update")}
            override suspend fun close() {closed++}
        }
        content {ResetPasswordScreen(onBack={back=true},recoveryLink="expired-test-link",service=api)}
        compose.onNodeWithTag("reset-password-error").assertExists()
        compose.onNodeWithTag("reset-new-password").assertDoesNotExist()
        compose.onNodeWithText("Back").performClick()
        compose.waitUntil(5000) {back}
        compose.runOnIdle {assertEquals(0,closed)}
    }
    @Test fun resetEmailValidatesLocallyAndOnlySendsAfterTheUserRequestsIt() {
        val api=Recovery()
        content {ResetPasswordScreen(onBack={},service=api)}
        compose.runOnIdle {assertEquals(0,api.sent)}
        compose.onNodeWithTag("reset-email").performTextReplacement("broken")
        compose.onNodeWithTag("reset-password-send").performScrollTo().performClick()
        compose.onNodeWithTag("reset-password-error").assertTextEquals("Enter a valid email address.")
        compose.runOnIdle {assertEquals(0,api.sent)}
        compose.onNodeWithTag("reset-email").performTextReplacement("alice@test.invalid")
        compose.onNodeWithTag("reset-password-send").performClick()
        compose.waitUntil(5000) {api.sent==1}
        compose.onNodeWithText("Email sent").assertIsDisplayed()
        compose.onNodeWithTag("reset-paste-link-toggle").assertDoesNotExist()
        compose.onNodeWithTag("reset-email-link").assertDoesNotExist()
        compose.onNodeWithTag("reset-link-verify").assertDoesNotExist()
        compose.onNodeWithTag("reset-new-password").assertDoesNotExist()
    }
    @Test fun newPasswordRequiresMatchingConfirmationAndRetainsInputForRetry() {
        val api=Recovery().apply {fail=true}
        content {ResetPasswordScreen(onBack={},recoveryLink="verified-test-link",service=api)}
        compose.runOnIdle {assertEquals(1,api.verified)}
        compose.onNodeWithTag("reset-email").assertDoesNotExist()
        compose.onNodeWithTag("reset-link-verify").assertDoesNotExist()
        compose.onNodeWithTag("reset-new-password").performTextReplacement("Strong1!")
        compose.onNodeWithTag("reset-confirm-password").performTextReplacement("Different1!")
        compose.onNodeWithTag("reset-password-save").performScrollTo().performClick()
        compose.onNodeWithTag("reset-password-error").assertTextEquals("Passwords don’t match.")
        compose.runOnIdle {assertEquals(0,api.saved)}
        compose.onNodeWithTag("reset-confirm-password").performTextReplacement("Strong1!")
        compose.onNodeWithTag("reset-password-save").performClick()
        compose.waitUntil(5000) {api.saved==1}
        compose.onNodeWithTag("reset-password-error").assertTextEquals("Couldn’t reset password. Try again.")
        compose.runOnIdle {api.fail=false}
        compose.onNodeWithTag("reset-password-save").performClick()
        compose.waitUntil(5000) {api.saved==2 && api.closed==1}
        compose.onNodeWithText("Password reset. Sign in with your new password.").assertIsDisplayed()
    }
    @Test fun deleteAccountRequiresEmailAndAcknowledgementAndNeverRunsOnCancel() {
        var deleted=0;var dismissed=0
        content {DeleteAccountDialog(user,onDismiss={dismissed++},onDeleted={},onDelete={deleted++})}
        compose.onNodeWithTag("delete-account-confirm").assertIsNotEnabled()
        compose.onNodeWithTag("delete-account-email").performTextReplacement("someone@test.invalid")
        compose.onNodeWithTag("delete-account-understood").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithTag("delete-account-confirm").assertIsNotEnabled()
        compose.onNodeWithTag("delete-account-email").performTextReplacement(user.email)
        compose.onNodeWithTag("delete-account-confirm").assertIsEnabled()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {assertEquals(0,deleted);assertEquals(1,dismissed)}
    }
    @Test fun openSplitDeletionShowsTheReasonAndPreservesConfirmation() {
        var finished = 0
        content {
            DeleteAccountDialog(user, onDismiss = {}, onDeleted = { finished++ }, onDelete = {
                throw GroupSplitInProgress()
            })
        }
        compose.onNodeWithTag("delete-account-email").performTextReplacement(user.email)
        compose.onNodeWithTag("delete-account-understood").performScrollTo().performClick()
        compose.onNodeWithTag("delete-account-confirm").performClick()
        compose.onNodeWithTag("delete-account-error").assertTextEquals(
            "Finish or end the active split bills in groups you created, then delete your account."
        )
        compose.onNodeWithTag("delete-account-email").assertTextContains(user.email)
        compose.onNodeWithTag("delete-account-understood").assertIsOn()
        compose.onNodeWithTag("delete-account-confirm").assertIsEnabled()
        compose.runOnIdle { assertEquals(0, finished) }
    }

    @Test fun failedDeletionKeepsConfirmationAndAllowsExplicitRetry() {
        var attempts=0;var finished=0
        content {DeleteAccountDialog(user,onDismiss={},onDeleted={finished++},onDelete={
            attempts++;if(attempts==1)error("offline")
        })}
        compose.onNodeWithTag("delete-account-email").performTextReplacement(user.email)
        compose.onNodeWithTag("delete-account-understood").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithTag("delete-account-confirm").performClick()
        compose.waitUntil(5000) {attempts==1}
        compose.onNodeWithTag("delete-account-error").assertExists()
        compose.runOnIdle {assertEquals(0,finished)}
        compose.onNodeWithTag("delete-account-confirm").performClick()
        compose.waitUntil(5000) {finished==1}
        compose.runOnIdle {assertEquals(2,attempts)}
    }
    @Test fun crownOnlyAppearsInMemberListAndCardIconsAlign() {
        val friend=user.copy(id=2,name="Bob")
        content {GroupDetailsContent(user,Group(10,"Trip",user.id),listOf(user,friend),emptyList(),
            groupCards=GroupCardState(10,cards=listOf(MemberGroupCard(1,"Alice"),MemberGroupCard(2,"Bob"))))}
        compose.onAllNodesWithContentDescription("Group owner",useUnmergedTree=true).assertCountEquals(1)
        val owner=compose.onNodeWithTag("member-card-icon-1",useUnmergedTree=true).performScrollTo().fetchSemanticsNode().boundsInRoot
        val peer=compose.onNodeWithTag("member-card-icon-2",useUnmergedTree=true).performScrollTo().fetchSemanticsNode().boundsInRoot
        assertEquals(owner.center.x,peer.center.x,1f)
        val crown=compose.onNodeWithContentDescription("Group owner",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        val remove=compose.onNodeWithTag("remove-member-2").fetchSemanticsNode().boundsInRoot
        assertEquals(crown.center.x,remove.center.x,1f)
        assertEquals(owner.center.y,crown.center.y,1f)
        compose.onNodeWithTag("member-group-card-1").performClick()
        compose.onNodeWithContentDescription("Group owner",useUnmergedTree=true).assertDoesNotExist()
    }
    @Test fun notificationBadgeShowsActualCountAndZeroIsAbsent() {
        var count by mutableIntStateOf(3)
        content {SocialUnreadDot("Unread",count=count)}
        compose.onNodeWithText("3").assertIsDisplayed()
        compose.runOnIdle {count=1}
        compose.onNodeWithText("1").assertIsDisplayed()
        compose.runOnIdle {count=0}
        compose.onNodeWithText("1").assertDoesNotExist()
    }
}
