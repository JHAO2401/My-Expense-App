package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.entity.GroupSplitInProgress
import java.io.IOException

/** Explain why account deletion failed. */
internal fun accountDeletionErrorMessage(failure: Throwable, language: String): String {
    val causes = generateSequence(failure) { it.cause }.toList()
    val detail = causes.joinToString(" ") { it.message.orEmpty() }
    fun message(english: String, chinese: String) = if (language == "zh") chinese else english

    return when {
        causes.any { it is GroupSplitInProgress } || detail.contains("group_split_in_progress") ->
            message(
                "Finish or end the active split bills in groups you created, then delete your account.",
                "你创建的群组还有进行中的分账。请先完成分账或点击「结束分账」，再删除账号。"
            )
        detail.contains("debt_account_outstanding") ->
            message(
                "Settle outstanding loans before deleting your account.",
                "请先结清借款，再删除账号。"
            )
        detail.contains("PGRST202") || detail.contains("Account deletion is unavailable") ->
            message(
                "Account deletion needs a service update. Please contact the app administrator.",
                "删除账号功能需要更新服务器，请联系应用管理员。"
            )
        detail.contains("Sign in again before deleting your account") ||
            detail.contains("PGRST301") || detail.contains("PGRST302") || detail.contains("PGRST303") ->
            message(
                "Your session has expired. Sign in again before deleting your account.",
                "登录状态已过期，请重新登录后再删除账号。"
            )
        detail.contains("File cleanup is incomplete") ->
            message(
                "Your uploaded files could not be fully removed. Retry deleting your account.",
                "上传文件尚未清理完成，请重试删除账号。"
            )
        causes.any { it is IOException } ->
            message(
                "Deletion incomplete. Check your connection and retry.",
                "删除未完成，请检查网络后重试。"
            )
        else ->
            message(
                "Deletion incomplete. Please try again.",
                "删除未完成，请重试。"
            )
    }
}
