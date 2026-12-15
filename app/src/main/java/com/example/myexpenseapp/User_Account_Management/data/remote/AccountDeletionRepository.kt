package com.example.myexpenseapp.data.remote

import android.content.Context
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.data.reminder.BillReminderScheduler
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Store the cloud path of a file to remove. */
@Serializable
internal data class AccountDeletionFile(val bucketId: String,val name: String)
internal object AccountDeletionRepository {
    /** Delete the confirmed account and its associated data. */
    suspend fun delete(context: Context,user: AppUser,confirmedEmail: String) {
        try { deleteChecked(context,user,confirmedEmail) }
        catch (failure: Exception) {
            if(failure.message.orEmpty().contains("debt_account_outstanding"))
                throw IllegalStateException(AppSettings.tr("Settle outstanding loans before deleting your account.","请先结清借款，再删除账号。"),failure)
            if (failure.message.orEmpty().contains("group_split_in_progress"))
                throw com.example.myexpenseapp.data.entity.GroupSplitInProgress()
            throw failure
        }
    }

    private suspend fun deleteChecked(context: Context,user: AppUser,confirmedEmail: String) {
        require(confirmedEmail.trim().equals(user.email,ignoreCase=true)) {"Confirm your account email."}
        val client=SupabaseClientProvider.client
        // Read-only readiness check happens before removing any files.
        check(client.postgrest.rpc("account_deletion_policy").decodeAs<String>()=="self_only_files_before_account_v2") {
            "Account deletion is unavailable. Please try again later."
        }
        val reminders=ExpenseRepository.getInstance(context).getBillsByUser(user.id)
        // The server supplies only this account's uploads. A failed batch leaves the
        // account signed in so the same confirmed operation can be retried.
        var finished=false
        repeat(10) {
            if(finished)return@repeat
            val files=client.postgrest.rpc("account_deletion_media").decodeList<AccountDeletionFile>()
            if(files.isEmpty()) {finished=true;return@repeat}
            files.groupBy {it.bucketId}.forEach {(bucket,rows)->
                rows.chunked(100).forEach {batch->client.storage.from(bucket).delete(batch.map {it.name})}
            }
        }
        check(finished || client.postgrest.rpc("account_deletion_media").decodeList<AccountDeletionFile>().isEmpty()) {
            "File cleanup is incomplete. Retry deleting your account."
        }
        check(client.postgrest.rpc("account_delete_own",buildJsonObject {
            put("p_confirm",true);put("p_email",confirmedEmail.trim())
        }).decodeAs<Boolean>()) {"Account deletion did not finish. Retry."}
        // A committed deletion stays successful even if a local cache cannot be removed.
        withContext(kotlinx.coroutines.NonCancellable+Dispatchers.IO) {
            reminders.forEach {runCatching {BillReminderScheduler.cancel(context,it.id)}}
            runCatching {client.auth.clearSession()}
            runCatching {AppSettings.clearDeletedAccount(context,user.id)}
        }
    }
}
