package com.example.myexpenseapp.ui.screens

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountDeletionErrorsTest {
    @Test
    fun openSplitExplainsHowToContinueInsteadOfReportingANetworkFailure() {
        val failure = IllegalStateException("group_split_in_progress")
        assertEquals(
            "Finish or end the active split bills in groups you created, then delete your account.",
            accountDeletionErrorMessage(failure, "en")
        )
        assertEquals(
            "你创建的群组还有进行中的分账。请先完成分账或点击「结束分账」，再删除账号。",
            accountDeletionErrorMessage(failure, "zh")
        )
    }

    @Test
    fun wrappedOutstandingDebtExplainsThatLoansNeedSettling() {
        val failure = IllegalStateException("Request failed", IllegalStateException("debt_account_outstanding"))
        assertEquals("请先结清借款，再删除账号。", accountDeletionErrorMessage(failure, "zh"))
    }

    @Test
    fun missingServiceDoesNotAskTheUserToRetryTheirConnection() {
        assertEquals(
            "Account deletion needs a service update. Please contact the app administrator.",
            accountDeletionErrorMessage(IllegalStateException("PGRST202"), "en")
        )
    }

    @Test
    fun expiredSessionAsksForSignIn() {
        assertEquals(
            "Your session has expired. Sign in again before deleting your account.",
            accountDeletionErrorMessage(IllegalStateException("PGRST301"), "en")
        )
    }

    @Test
    fun networkFailureKeepsConnectionAdvice() {
        assertEquals(
            "Deletion incomplete. Check your connection and retry.",
            accountDeletionErrorMessage(IllegalStateException("Request failed", IOException("offline")), "en")
        )
    }

    @Test
    fun unexpectedServerDetailsAreNotDisplayed() {
        assertEquals(
            "Deletion incomplete. Please try again.",
            accountDeletionErrorMessage(IllegalStateException("Internal details and request headers"), "en")
        )
    }

    @Test
    fun incompleteMediaCleanupAllowsAnExplicitRetry() {
        assertEquals(
            "上传文件尚未清理完成，请重试删除账号。",
            accountDeletionErrorMessage(IllegalStateException("File cleanup is incomplete. Retry deleting your account."), "zh")
        )
    }
}
