package com.example.myexpenseapp.data.repository

import android.content.Context
import com.example.myexpenseapp.BuildConfig
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*

/** Report that the debt service needs an update. */
internal class PersonDebtUnavailable(cause: Exception): IllegalStateException(AppSettings.tr(
    "Loans need a service update before they can be recorded.","借款功能需要先更新服务，才能记录。"),cause)

/** Define loan and repayment operations. */
internal interface PersonDebtService {
    /** Load loans involving the current user. */
    suspend fun loans(): List<PersonDebtLoan>
    /** Read the current details as one snapshot. */
    suspend fun snapshot(): PersonDebtResult? = null
    /** Calculate the remaining share before lending. */
    suspend fun quote(key: SplitSessionKey,person: String): PersonLoanQuote
    /** Calculate the remaining amount for selected receipt items. */
    suspend fun itemQuote(key:SplitSessionKey,person:String,guestBorrow:Boolean=false):PersonLoanQuote = quote(key,person)
    /** Load loans connected to this bill. */
    suspend fun billLoans(key:SplitSessionKey):List<PersonDebtLoan> = loans().filter {it.ownerId==key.ownerId && it.billId==key.billId}
    /** Check outstanding debt for the selected bills. */
    suspend fun billStatuses(keys:List<SplitSessionKey>):List<SplitDebtBillStatus> = keys.distinct().map {key->
        val rows=billLoans(key)
        SplitDebtBillStatus(key.ownerId,key.billId,rows.isNotEmpty(),rows.sumOf {it.remainingCents})
    }
    /** Submit a loan or repayment request. */
    suspend fun execute(request: PersonDebtRequest): PersonDebtResult
    /** Remove a loan that can still be cancelled. */
    suspend fun remove(loanId: String): PersonDebtResult = error("Loan removal is unavailable.")
    /** Find the request waiting for a retry. */
    fun pending(userId: Long): PersonDebtRequest? = null
}

/** Load loans and submit lending or repayment requests. */
internal class PersonDebtRepository(context: Context): PersonDebtService {
    private val client get()=SupabaseClientProvider.client
    private val store=PersonDebtPendingStore(context)
    /** Find the request waiting for a retry. */
    override fun pending(userId: Long)=store.load(userId)
    private suspend fun <T> call(work:suspend ()->T): T = try {work()}
    catch(cancelled: CancellationException){throw cancelled}
    catch(error: Exception){
        val message=error.message.orEmpty()
        if(message.contains("PGRST202") || message.contains("Could not find the function"))
            throw PersonDebtUnavailable(error)
        val translated=when {
            message.contains("debt_access")->AppSettings.tr("This person or bill is no longer available for this action.","目前无法为这个人或账单执行此操作。")
            message.contains("debt_wallet")->AppSettings.tr("Choose your own personal wallet. App recipients also need a personal wallet.","请选择你自己的个人钱包；App 收款人也需要有个人钱包。")
            message.contains("debt_insufficient")->AppSettings.tr("This wallet does not have enough available money.","这个钱包的可用余额不足。")
            message.contains("debt_already_funded")->AppSettings.tr("This person's share has already been funded.","此人的份额已获得全额代付。")
            message.contains("debt_changed")->AppSettings.tr("The bill or debt changed. Review the latest amounts.","账单或欠款已更新，请重新核对金额。")
            message.contains("debt_settled")->AppSettings.tr("This debt has already been settled.","这笔欠款已经结清。")
            message.contains("debt_items")->AppSettings.tr("Choose the items being paid for and review their remaining amounts.","请选择代付的商品，并核对尚可代付金额。")
            message.contains("debt_amount")->AppSettings.tr("Enter a valid amount within the amount owed.","请输入不超过欠款的有效金额。")
            message.contains("debt_account_outstanding")->AppSettings.tr("Settle your loans before deleting this account.","请先结清借款，再删除账号。")
            else->null
        }
        if(translated!=null)throw IllegalStateException(translated,error) else throw error
    }
    /** Load loans involving the current user. */
    override suspend fun loans(): List<PersonDebtLoan> = call {
        client.postgrest.rpc("person_debt_list").decodeList<PersonDebtLoan>()
    }
    /** Read the current details as one snapshot. */
    override suspend fun snapshot(): PersonDebtResult? = try {
        call {client.postgrest.rpc("person_debt_snapshot").decodeAs<PersonDebtResult>()}
    } catch(_: PersonDebtUnavailable){null}

    /** Calculate the remaining share before lending. */
    override suspend fun quote(key: SplitSessionKey,person: String): PersonLoanQuote = call {
        client.postgrest.rpc("person_debt_quote",buildJsonObject {
            put("p_owner_id",key.ownerId);put("p_bill_id",key.billId);put("p_person",person)
        }).decodeAs<PersonLoanQuote>()
    }
    /** Calculate the remaining amount for selected receipt items. */
    override suspend fun itemQuote(key:SplitSessionKey,person:String,guestBorrow:Boolean):PersonLoanQuote = call {
        client.postgrest.rpc("split_debt_quote",buildJsonObject {
            put("p_owner_id",key.ownerId);put("p_bill_id",key.billId);put("p_person",person)
            put("p_kind",if(guestBorrow)"GUEST_BORROW" else "LEND")
        }).decodeAs<PersonLoanQuote>()
    }
    /** Load loans connected to this bill. */
    override suspend fun billLoans(key:SplitSessionKey):List<PersonDebtLoan> = try {
        call {client.postgrest.rpc("split_debt_summary",buildJsonObject {
            put("p_owner_id",key.ownerId);put("p_bill_id",key.billId)
        }).decodeList<PersonDebtLoan>()}
    }catch(_:PersonDebtUnavailable){loans().filter {it.ownerId==key.ownerId && it.billId==key.billId}}
    /** Check outstanding debt for the selected bills. */
    override suspend fun billStatuses(keys:List<SplitSessionKey>):List<SplitDebtBillStatus> = keys.distinct().chunked(100).flatMap {batch->
        call {client.postgrest.rpc("split_debt_status",buildJsonObject {
            put("p_bills",JsonArray(batch.map {key->buildJsonObject {put("ownerId",key.ownerId);put("billId",key.billId)}}))
        }).decodeList<SplitDebtBillStatus>()}
    }
    /** Remove a loan that can still be cancelled. */
    override suspend fun remove(loanId: String): PersonDebtResult = call {
        client.postgrest.rpc("split_debt_remove", buildJsonObject {
            put("p_loan_id", loanId)
        }).decodeAs<PersonDebtResult>()
    }

    /** Submit a loan or repayment request. */
    override suspend fun execute(request: PersonDebtRequest): PersonDebtResult {
        store.save(request)
        try {
            val result=call {
                val wallet = if (request.recordOnly) JsonNull else JsonPrimitive(request.walletId)
                if (request.loanKey != null) {
                    client.postgrest.rpc("split_debt_record", buildJsonObject {
                        put("p_owner_id", request.loanKey.ownerId)
                        put("p_bill_id", request.loanKey.billId)
                        put("p_person", request.person.id)
                        put("p_borrow", request.kind == "RECORD_BORROW")
                        put("p_cents", request.amountCents)
                        put("p_request", request.id)
                    }).decodeAs<PersonDebtResult>()
                } else if(request.settlementKey!=null){
                    client.postgrest.rpc("split_debt_settle",buildJsonObject {
                        put("p_owner_id",request.settlementKey.ownerId);put("p_bill_id",request.settlementKey.billId)
                        put("p_person",request.person.id);put("p_wallet_id",wallet)
                        put("p_amount_cents",request.amountCents);put("p_expected_cents",request.expectedCents)
                        put("p_full",request.full);put("p_kind",request.kind);put("p_request",request.id)
                    }).decodeAs<PersonDebtResult>()
                } else if(request.selectedItems!=null || request.kind=="GUEST_BORROW") {
                    val quote=checkNotNull(request.quote)
                    client.postgrest.rpc("split_debt_fund",buildJsonObject {
                        put("p_owner_id",quote.ownerId);put("p_bill_id",quote.billId);put("p_person",request.person.id)
                        put("p_kind",request.kind);put("p_wallet_id",request.walletId)
                        put("p_given_cents",request.amountCents);put("p_cost_cents",request.costReceiptCents?.let(::JsonPrimitive) ?: JsonNull)
                        put("p_remaining_cents",quote.remainingBaseCents);put("p_basis",quote.basis);put("p_request",request.id)
                        put("p_items",JsonArray(request.selectedItems.orEmpty().map(::JsonPrimitive)))
                    }).decodeAs<PersonDebtResult>()
                } else if(request.kind=="LEND") {
                    val quote=checkNotNull(request.quote)
                    client.postgrest.rpc("person_debt_lend",buildJsonObject {
                        put("p_owner_id",quote.ownerId);put("p_bill_id",quote.billId);put("p_person",request.person.id)
                        put("p_wallet_id",request.walletId);put("p_given_cents",request.amountCents)
                        put("p_remaining_cents",quote.remainingBaseCents)
                        put("p_cost_cents",request.costReceiptCents?.let(::JsonPrimitive) ?: JsonNull)
                        put("p_basis",quote.basis);put("p_request",request.id)
                    }).decodeAs<PersonDebtResult>()
                } else client.postgrest.rpc("person_debt_settle",buildJsonObject {
                    put("p_person",request.person.id);put("p_wallet_id",wallet)
                    put("p_amount_cents",request.amountCents);put("p_expected_cents",request.expectedCents)
                    put("p_full",request.full);put("p_kind",request.kind);put("p_request",request.id)
                }).decodeAs<PersonDebtResult>()
            }
            store.clear(request.userId,request.id)
            return result
        } catch(cancelled: CancellationException){throw cancelled}
        catch(error: Exception) {
            // Definite server rejection cannot have moved money. Network failures retain the exact retry.
            val message=generateSequence(error as Throwable?){it.cause}.joinToString(" "){it.message.orEmpty()}
            if(listOf("debt_insufficient","debt_already_funded","debt_changed","debt_settled","debt_amount",
                    "debt_access","debt_wallet","debt_items","debt_request_changed","PGRST202").any(message::contains))
                store.clear(request.userId,request.id)
            throw error
        }
    }
}

/** Keep a debt request available for a safe retry. */
internal class PersonDebtPendingStore(context: Context) {
    private val prefs=context.getSharedPreferences("person_debt_pending",Context.MODE_PRIVATE)
    private val json=Json {ignoreUnknownKeys=true;encodeDefaults=true}
    private fun key(userId:Long)=BuildConfig.SUPABASE_URL+"|"+userId
    /** Load the user's pending debt request. */
    fun load(userId:Long):PersonDebtRequest?=prefs.getString(key(userId),null)?.let {json.decodeFromString<PersonDebtRequest>(it)}
    /** Save the exact debt request for a safe retry. */
    fun save(request:PersonDebtRequest){
        val old=load(request.userId)
        check(old==null || old==request){AppSettings.tr("Retry the previous loan or repayment first.","请先重试上一笔借款或还款。")}
        check(prefs.edit().putString(key(request.userId),json.encodeToString(PersonDebtRequest.serializer(),request)).commit())
    }
    /** Clear the completed pending debt request. */
    fun clear(userId:Long,id:String){
        if(load(userId)?.id==id)check(prefs.edit().remove(key(userId)).commit())
    }
}
