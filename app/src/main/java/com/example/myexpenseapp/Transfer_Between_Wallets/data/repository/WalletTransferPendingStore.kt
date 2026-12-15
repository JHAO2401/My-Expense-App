package com.example.myexpenseapp.data.repository

import android.content.Context
import com.example.myexpenseapp.data.entity.WalletTransferRequest
import kotlinx.serialization.json.Json

/** Written before a network request so a lost reply can be retried with the same id after restart. */
internal class WalletTransferPendingStore(context: Context) {
    private val prefs=context.getSharedPreferences("wallet_transfer_pending",Context.MODE_PRIVATE)
    /** Load the user's pending wallet transfer. */
    fun load(userId: Long): WalletTransferRequest?=prefs.getString(com.example.myexpenseapp.BuildConfig.SUPABASE_URL+"|"+userId,null)?.let {
        Json.decodeFromString<WalletTransferRequest>(it)
    }
    /** Save the exact transfer request for a safe retry. */
    fun save(userId: Long,request: WalletTransferRequest) {
        val existing=load(userId)
        check(existing==null || existing==request) {"Finish checking the previous transfer first."}
        check(prefs.edit().putString(com.example.myexpenseapp.BuildConfig.SUPABASE_URL+"|"+userId,Json.encodeToString(WalletTransferRequest.serializer(),request)).commit()) {
            "Could not prepare the transfer. Please retry."
        }
    }
    /** Clear the completed pending transfer. */
    fun clear(userId: Long,requestId: String) {
        if(load(userId)?.requestId==requestId)prefs.edit().remove(com.example.myexpenseapp.BuildConfig.SUPABASE_URL+"|"+userId).commit()
    }
}
