package com.example.myexpenseapp.data.repository

import android.content.Context
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Budget
import com.example.myexpenseapp.data.entity.BillSchedule
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.categoryNameExists
import com.example.myexpenseapp.data.entity.ExpenseShare
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.data.entity.GroupExpense
import com.example.myexpenseapp.data.entity.GroupMember
import com.example.myexpenseapp.data.entity.RecurringBill
import com.example.myexpenseapp.data.entity.SavingsGoal
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.entity.canDeleteCard
import com.example.myexpenseapp.data.entity.walletNameExists
import com.example.myexpenseapp.data.entity.legacyFinanceNoticeKey
import com.example.myexpenseapp.data.entity.requireBudgetRoom
import com.example.myexpenseapp.data.entity.requireSavingsRoom
import com.example.myexpenseapp.data.entity.withStoredAmount
import com.example.myexpenseapp.data.entity.storedMoneyAmount
import com.example.myexpenseapp.data.entity.positiveStoredMoneyAmount
import com.example.myexpenseapp.data.reminder.AchievementNotificationHelper
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.remote.SupabaseAuthRepository
import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Cloud-only repository. All app data is read from and written to Supabase.
 * The public API stays synchronous for existing screens; network work is dispatched to IO.
 */
class ExpenseRepository private constructor(
    private val appContext: Context
) {
    private val client get() = SupabaseClientProvider.client

    /** Kept for call-site compatibility; the remote repository owns no local database. */
    fun open() = Unit

    private suspend fun <T> request(block: suspend () -> T): T = try {block()} catch(e: Exception) {
        val message=e.message.orEmpty()
        when {
            message.contains("group_member_has_balance") -> throw com.example.myexpenseapp.data.entity.GroupMemberHasBalance()
            message.contains("group_split_in_progress") -> throw com.example.myexpenseapp.data.entity.GroupSplitInProgress()
            message.contains("category_name_taken") -> throw IllegalStateException(AppSettings.tr(
                "A category with this name already exists for this type. Choose another name.","该类型已存在同名分类，请换一个名称。"),e)
            message.contains("wallet_balance_nonzero") -> throw IllegalStateException(AppSettings.tr(
                "This card still has a balance. Transfer or clear it before deleting the card.","这个卡片仍有余额，请先转移或清空余额再删除。"),e)
            message.contains("wallet_name_taken") -> throw IllegalStateException(AppSettings.tr(
                "A card with this name already exists. Choose another name.","这个卡片名称已存在，请换一个名称。"),e)
            message.contains("finance_budget_limit") -> throw IllegalStateException(AppSettings.tr(
                "Budget limit reached. Reduce this expense or edit your budget.","预算余额不足，请减少金额或修改预算。"),e)
            message.contains("finance_savings_limit") -> throw IllegalStateException(AppSettings.tr(
                "Savings target reached. Reduce the deposit or increase the target.","不能超出储蓄目标，请减少存入金额或提高目标。"),e)
            else -> throw e
        }
    }

    private suspend inline fun <reified T> read(table: String): List<T> =
        client.from(table).select().decodeList<T>()

    private suspend inline fun <reified T, reified V : Any> insertReturning(table: String, value: V,returnColumns: Columns = Columns.ALL): T =
        client.from(table).insert<V>(values = listOf(value)) { select(columns=returnColumns) }.decodeList<T>().single()

    private suspend fun updateUserName(userId: Long, name: String) {
        client.from("app_user").update(UserNameUpdate(name)) { filter { eq("id", userId) } }
    }

    /** Find an account by its email address. */
    // ---------- User ----------
    suspend fun getUserByEmail(email: String): AppUser? = request {
        client.postgrest.rpc("find_app_user_by_email", buildJsonObject { put("lookup_email", email.trim()) })
            .decodeList<CloudAppUser>()
            .firstOrNull()
            ?.toAppUser()
    }

    /** Load accounts visible to the current user. */
    suspend fun getVisibleUsers(): List<AppUser> = request {
        read<CloudAppUser>("app_user").map(CloudAppUser::toAppUser)
    }

    /** Load the selected user's profile. */
    suspend fun getUserById(id: Long): AppUser? = request {
        read<CloudAppUser>("app_user").firstOrNull { it.id == id }?.toAppUser()
    }

    /** Change the user's password after verification. */
    suspend fun updateUserPassword(userId: Long, currentPassword: String, newPassword: String): Boolean = request {
        val current = SupabaseAuthRepository.currentAppUser()
        if (current?.id != userId) return@request false
        SupabaseAuthRepository.updatePassword(currentPassword, newPassword)
        true
    }

    /** Update the current user's profile details. */
    suspend fun updateUserProfile(userId: Long, name: String): Boolean = request {
        updateUserName(userId, name)
        getUserById(userId)?.name == name
    }

    /** Load the user's friends. */
    suspend fun getFriendsByUser(userId: Long): List<AppUser> = request {
        val friendIds = client.from("user_friend").select(columns = Columns.list("userId,friendId"))
            .decodeList<FriendRow>()
            .filter { it.userId == userId }
            .map { it.friendId }
            .toSet()
        read<CloudAppUser>("app_user")
            .filter { it.id in friendIds }
            .map(CloudAppUser::toAppUser)
            .sortedBy { it.name.lowercase() }
    }

    /** Add a friendship for the selected users. */
    suspend fun addFriend(userId: Long, friendId: Long): Boolean = request {
        if (userId == friendId) return@request false
        check(SupabaseAuthRepository.currentAppUser()?.id == userId)
        SocialRepository().requestFriend(friendId)
        true
    }

    /** Remove the selected friendship. */
    suspend fun removeFriend(userId: Long, friendId: Long) = request {
        check(SupabaseAuthRepository.currentAppUser()?.id == userId)
        client.postgrest.rpc("social_remove_friend", buildJsonObject { put("target_user_id", friendId) })
    }

    /** Load the user's wallets. */
    // ---------- Wallet ----------
    suspend fun getWalletsByUser(userId: Long): List<Wallet> = request {
        client.from("wallet").select {
            filter { eq("userId", userId) }
        }.decodeList<Wallet>()
            .map { wallet -> wallet.copy(includeSavingsInBalance = AppSettings.walletIncludesSavings(appContext, wallet.id)) }
            .sortedWith(compareByDescending<Wallet> { it.isDefault }.thenBy { it.name })
    }

    /** Find the user's default wallet. */
    suspend fun getDefaultWallet(userId: Long): Wallet? = getWalletsByUser(userId).firstOrNull { it.isDefault }

    private suspend fun requireAvailableWalletName(wallet: Wallet,exceptId: Long? = null) {
        require(wallet.name.isNotBlank()) {AppSettings.tr("Enter a card name.","请输入卡片名称。")}
        require(!walletNameExists(getWalletsByUser(wallet.userId),wallet.userId,wallet.name,exceptId)) {
            AppSettings.tr("A card with this name already exists. Choose another name.","这个卡片名称已存在，请换一个名称。")
        }
    }

    /** Create a wallet for the user. */
    suspend fun insertWallet(wallet: Wallet): Long = request {
        requireAvailableWalletName(wallet)
        val id = insertReturning<Wallet, WalletInsert>("wallet", WalletInsert(wallet.userId, wallet.name.trim(), storedMoneyAmount(wallet.balance), wallet.currency, wallet.color, wallet.isDefault)).id
        AppSettings.setWalletIncludesSavings(appContext, id, wallet.includeSavingsInBalance)
        id
    }

    /** Save changes to the selected wallet. */
    suspend fun updateWallet(wallet: Wallet): Boolean = request {
        requireAvailableWalletName(wallet,exceptId=wallet.id)
        if (wallet.isDefault) {
            read<Wallet>("wallet").filter { it.userId == wallet.userId && it.id != wallet.id && it.isDefault }
                .forEach { other -> client.from("wallet").update(WalletUpdate(isDefault = false, name = other.name, color = other.color)) { filter { eq("id", other.id); eq("userId", wallet.userId) } } }
        }
        client.from("wallet").update(WalletSettingsUpdate(wallet.name.trim(), wallet.color, wallet.isDefault)) { filter { eq("id", wallet.id); eq("userId", wallet.userId) } }
        AppSettings.setWalletIncludesSavings(appContext, wallet.id, wallet.includeSavingsInBalance)
        true
    }

    /** Delete a wallet that can safely be removed. */
    suspend fun deleteWallet(walletId: Long, userId: Long): Boolean = request {
        val wallets = read<Wallet>("wallet").filter { it.userId == userId }
        val source = wallets.firstOrNull { it.id == walletId } ?: return@request false
        if (!source.canDeleteCard()) return@request false
        val related = read<Transaction>("transaction_record").filter { it.walletId == walletId && it.userId == userId }
        val destination = wallets.firstOrNull { it.id != walletId }
        if (related.isNotEmpty() && destination == null) return@request false
        if (destination != null) {
            related.forEach { tx ->
                client.from("transaction_record").update(TransactionWalletUpdate(destination.id)) {
                    filter { eq("id", tx.id); eq("userId", userId) }
                }
            }
        }
        // Recheck the balance in the DELETE itself, including concurrent deposits.
        val deleted = client.from("wallet").delete {
            filter { eq("id", walletId); eq("userId", userId); eq("balance", 0.0) }
            select()
        }.decodeList<Wallet>().isNotEmpty()
        if (deleted && source.isDefault && destination != null) {
            client.from("wallet").update(WalletSettingsUpdate(destination.name, destination.color, true)) {
                filter { eq("id", destination.id); eq("userId", userId) }
            }
        }
        deleted
    }

    /** Find a wallet transfer waiting for a retry. */
    internal fun pendingWalletTransfer(userId: Long)=WalletTransferPendingStore(appContext).load(userId)

    /** Transfer money between the user's wallets. */
    internal suspend fun transferBetweenWallets(userId: Long,transfer: com.example.myexpenseapp.data.entity.WalletTransferRequest): com.example.myexpenseapp.data.entity.WalletTransferResult {
        check(SupabaseAuthRepository.currentAppUser()?.id==userId)
        val pending=WalletTransferPendingStore(appContext)
        pending.save(userId,transfer)
        try {
            val result=client.postgrest.rpc("wallet_transfer",buildJsonObject {
                put("p_from_wallet_id",transfer.fromId);put("p_to_wallet_id",transfer.toId)
                put("p_amount_cents",transfer.amountCents);put("p_request",transfer.requestId)
            }).decodeAs<com.example.myexpenseapp.data.entity.WalletTransferResult>()
            pending.clear(userId,transfer.requestId)
            return result.copy(wallets=result.wallets.map {it.copy(includeSavingsInBalance=AppSettings.walletIncludesSavings(appContext,it.id))})
        } catch(failure:io.github.jan.supabase.postgrest.exception.PostgrestRestException) {
            val message=failure.message.orEmpty()
            val explanation=when {
                failure.code=="PGRST202" -> AppSettings.tr("Wallet transfers are not available yet. Please update the service.","钱包转账尚未开放，请先更新服务。")
                message.contains("wallet_transfer_insufficient") -> AppSettings.tr("Not enough money in the source wallet.","转出钱包余额不足。")
                message.contains("wallet_transfer_own_cards") -> AppSettings.tr("Choose two of your own cards.","请选择你自己的两张卡片。")
                message.contains("wallet_transfer_request_changed") -> AppSettings.tr("This transfer request has changed. Reopen the transfer panel.","转账请求已变更，请重新打开转账面板。")
                else -> AppSettings.tr("The transfer was not completed. Check the cards and amount.","转账未完成，请检查卡片和金额。")
            }
            if(failure.code?.matches(Regex("[0-9A-Z]{5}"))==true || failure.code=="PGRST202") {
                pending.clear(userId,transfer.requestId)
                throw com.example.myexpenseapp.data.entity.WalletTransferRejected(explanation)
            }
            throw failure
        }
    }

    /** Save the updated wallet balance. */
    suspend fun updateWalletBalance(walletId: Long, newBalance: Double) = request {
        client.from("wallet").update(WalletBalanceUpdate(newBalance)) { filter { eq("id", walletId) } }
    }

    /** Load income or expense categories for the user. */
    // ---------- Category ----------
    suspend fun getCategories(userId: Long, type: String): List<Category> = request {
        client.from("category").select {
            filter { eq("type", type) }
        }.decodeList<Category>()
            .filter { it.userId == null || it.userId == userId }
            .sortedBy { it.name.lowercase() }
    }

    /** Load all categories available to the user. */
    suspend fun getCategoriesForUser(userId: Long): List<Category> = request {
        read<Category>("category")
            .filter { it.userId == null || it.userId == userId }
            .sortedBy { it.name.lowercase() }
    }

    /** Find the selected category. */
    suspend fun getCategoryById(id: Long): Category? = request { read<Category>("category").firstOrNull { it.id == id } }

    private suspend fun requireAvailableCategoryName(category: Category,exceptId: Long? = null) {
        val ownerId=requireNotNull(category.userId)
        require(category.name.isNotBlank()) {AppSettings.tr("Enter a category name.","请输入分类名称。")}
        require(!categoryNameExists(getCategories(ownerId,category.type.name),ownerId,category.name,category.type,exceptId)) {
            AppSettings.tr("A category with this name already exists for this type. Choose another name.","该类型已存在同名分类，请换一个名称。")
        }
    }

    /** Create a custom category. */
    suspend fun insertCategory(category: Category): Long = request {
        requireAvailableCategoryName(category)
        insertReturning<Category, CategoryInsert>("category", CategoryInsert(category.userId, category.name.trim(), category.type.name, category.icon, category.color)).id
    }

    /** Save changes to a custom category. */
    suspend fun updateCategory(category: Category): Boolean = request {
        val ownerId = category.userId ?: return@request false
        requireAvailableCategoryName(category,exceptId=category.id)
        client.from("category").update(category.copy(name=category.name.trim())) { filter { eq("id", category.id); eq("userId", ownerId) } }
        true
    }

    /** Delete the selected custom category. */
    suspend fun deleteCategory(categoryId: Long, userId: Long): Boolean = request {
        client.from("category").delete {
            filter { eq("id", categoryId); eq("userId", userId) }
            select()
        }.decodeList<Category>().isNotEmpty()
    }

    /** Load the user's budgets. */
    // ---------- Budget ----------
    suspend fun getBudgetsByUser(userId: Long): List<Budget> = request {
        client.from("budget").select {
            filter { eq("userId", userId) }
        }.decodeList<Budget>().sortedByDescending { it.periodMonth }
    }

    /** Create a budget for the user. */
    suspend fun insertBudget(budget: Budget): Long = request {
        insertReturning<Budget, BudgetInsert>("budget", BudgetInsert(budget.userId, budget.categoryId, positiveStoredMoneyAmount(budget.amount), budget.periodMonth, budget.periodType.name, budget.startDate, budget.endDate, budget.alertThreshold, budget.timeZoneId)).id
    }

    /** Save changes to the selected budget. */
    suspend fun updateBudget(budget: Budget): Boolean = request {
        client.from("budget").update(budget.copy(amount=positiveStoredMoneyAmount(budget.amount))) { filter { eq("id", budget.id); eq("userId", budget.userId) } }
        true
    }

    /** Delete the selected budget. */
    suspend fun deleteBudget(id: Long, userId: Long): Boolean = request {
        client.from("budget").delete { filter { eq("id", id); eq("userId", userId) } }
        true
    }

    /** Load the user's savings goals. */
    // ---------- Savings Goal ----------
    suspend fun getSavingsGoalsByUser(userId: Long): List<SavingsGoal> = request {
        client.from("savings_goal").select {
            filter { eq("userId", userId) }
        }.decodeList<SavingsGoal>().sortedBy { it.targetDate }
    }

    /** Create a savings goal. */
    suspend fun insertSavingsGoal(goal: SavingsGoal): Long = request {
        insertReturning<SavingsGoal, SavingsGoalInsert>("savings_goal", SavingsGoalInsert(goal.userId, goal.name, positiveStoredMoneyAmount(goal.targetAmount), storedMoneyAmount(goal.currentAmount), goal.targetDate, goal.icon, goal.color, goal.autoSaveIncome, storedMoneyAmount(goal.autoSaveAmount))).id
    }

    /** Save changes to a savings goal. */
    suspend fun updateSavingsGoal(goal: SavingsGoal): Boolean = request {
        // Settings must not overwrite progress saved concurrently by another device.
        client.from("savings_goal").update(SavingsGoalSettingsUpdate(
            goal.name, positiveStoredMoneyAmount(goal.targetAmount), goal.targetDate,
            goal.icon, goal.color, goal.autoSaveIncome, storedMoneyAmount(goal.autoSaveAmount)
        )) { filter { eq("id", goal.id); eq("userId", goal.userId) } }
        AchievementNotificationHelper.refresh(appContext,this,goal.userId)
        true
    }

    /** Explicit zero is required: SavingsGoal's default-valued progress can be omitted by serialization. */
    suspend fun resetSavingsGoal(goal: SavingsGoal): SavingsGoal? = request {
        client.from("savings_goal").update(SavingsGoalProgressUpdate(0.0)) {
            filter {
                eq("id", goal.id); eq("userId", goal.userId)
                eq("currentAmount", goal.currentAmount)
            }
            select()
        }.decodeList<SavingsGoal>().singleOrNull()
    }

    /** Move money from a wallet into a savings goal. */
    suspend fun contributeToSavingsGoal(goalId: Long, userId: Long, walletId: Long, amount: Double): SavingsGoal? = request {
        val storedAmount=positiveStoredMoneyAmount(amount)
        if (!storedAmount.isFinite() || storedAmount <= 0.0) return@request null
        FinanceConfirmations.run {consent->
            val goal=getSavingsGoalsByUser(userId).firstOrNull {it.id==goalId}
                ?: return@run null
            if(!consent.savings)requireSavingsRoom(goal,storedAmount)
            client.postgrest.rpc(if(consent.savings)"contribute_to_savings_goal_confirmed" else "contribute_to_savings_goal",buildJsonObject {
                put("p_user_id",userId);put("p_goal_id",goalId);put("p_wallet_id",walletId);put("p_amount",storedAmount)
                if(consent.savings)put("p_continue",true)
            }).decodeList<SavingsGoal>().firstOrNull().also {
                if(it!=null)AchievementNotificationHelper.refresh(appContext,this,userId)
            }
        }
    }

    /** Delete the selected savings goal. */
    suspend fun deleteSavingsGoal(id: Long, userId: Long): Boolean = request {
        client.from("savings_goal").delete { filter { eq("id", id); eq("userId", userId) } }
        true
    }

    /** Save an income or expense and update its wallet. */
    // ---------- Transaction ----------
    suspend fun insertTransaction(tx: Transaction): Long {
        val storedTx=tx.withStoredAmount()
        require(storedTx.amount.isFinite() && storedTx.amount > 0.0) { "Enter a finite, positive transaction amount." }
        val id = request {FinanceConfirmations.run {consent->
            if(!consent.budget && storedTx.type==TransactionType.EXPENSE)requireBudgetRoom(storedTx,getBudgetsByUser(storedTx.userId),getTransactionsByUser(storedTx.userId))
            val payload = TransactionInsert(
                storedTx.walletId, storedTx.categoryId, storedTx.userId, storedTx.amount, storedTx.type.name, storedTx.note,
                storedTx.date, storedTx.receiptImageUri, storedTx.groupExpenseId, storedTx.recurringBillId
            )
            client.postgrest.rpc(if(consent.budget)"record_transaction_confirmed" else "record_transaction",buildJsonObject {
                put("p_transaction",Json.encodeToJsonElement(payload))
                if(consent.budget)put("p_continue",true)
            }).decodeList<Transaction>().single().id
        }}
        if (id > 0L) {
            AchievementNotificationHelper.onTransactionSaved(appContext, this, storedTx.copy(id = id))
        }
        return id
    }

    /** Save an expense funded from savings. */
    suspend fun insertTransactionUsingSavings(tx: Transaction): Long {
        val storedTx=tx.withStoredAmount()
        require(storedTx.type==TransactionType.EXPENSE && storedTx.amount.isFinite() && storedTx.amount>0)
        val id=request {FinanceConfirmations.run {consent->
            if(!consent.budget)requireBudgetRoom(storedTx,getBudgetsByUser(storedTx.userId),getTransactionsByUser(storedTx.userId))
            client.postgrest.rpc(if(consent.budget)"record_transaction_using_savings_confirmed" else "record_transaction_using_savings",buildJsonObject {
                put("p_transaction",Json {encodeDefaults=true}.encodeToJsonElement(storedTx))
                if(consent.budget)put("p_continue",true)
            }).decodeList<Transaction>().single().id
        }}
        AchievementNotificationHelper.onTransactionSaved(appContext,this,storedTx.copy(id=id))
        return id
    }

    /** Find the transaction linked to this receipt. */
    suspend fun findReceiptTransaction(userId: Long, reference: String): Transaction? = request {
        client.from("transaction_record").select {
            filter {
                eq("userId", userId)
                eq("receiptImageUri", reference)
            }
            limit(1)
        }.decodeList<Transaction>().firstOrNull()
    }

    /** Load the user's income and expense records. */
    suspend fun getTransactionsByUser(userId: Long): List<Transaction> = request {
        client.from("transaction_record").select {
            filter { eq("userId", userId) }
            order("date", Order.DESCENDING)
        }.decodeList<Transaction>()
    }

    /** Load transactions from the recent activity period. */
    suspend fun getRecentTransactionsByUser(
        userId: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Transaction> = request {
        val result = mutableListOf<Transaction>()
        val pageSize = 500L
        var offset = 0L
        do {
            val page = client.from("transaction_record").select {
                filter {
                    eq("userId", userId)
                    gt("date", nowMillis - com.example.myexpenseapp.data.entity.TransactionTimeline.WINDOW_MILLIS)
                    lte("date", nowMillis)
                }
                order("date", Order.DESCENDING)
                order("id", Order.DESCENDING)
                range(offset, offset + pageSize - 1)
            }.decodeList<Transaction>()
            result += page
            offset += pageSize
        } while (page.size == pageSize.toInt())
        result.distinctBy { it.id }
    }

    /** Delete a transaction and update its financial totals. */
    suspend fun deleteTransaction(id: Long) = request {
        val tx = read<Transaction>("transaction_record").firstOrNull { it.id == id } ?: return@request
        client.from("transaction_record").delete { filter { eq("id", id) } }
        val wallet = getWalletsByUser(tx.userId).firstOrNull { it.id == tx.walletId }
        if (wallet != null) {
            val restored = if (tx.type == TransactionType.INCOME) wallet.balance - tx.amount else wallet.balance + tx.amount
            updateWalletBalance(wallet.id, restored)
        }
    }

    /** Check for budget and savings notifications. */
    suspend fun checkFinanceAchievements(transactionId:Long?=null):List<UserNotification> = request {
        client.postgrest.rpc("finance_check_achievements",buildJsonObject {
            transactionId?.let {put("p_transaction_id",it)}
        }).decodeList<UserNotification>()
    }

    /** Load the user's account notifications. */
    suspend fun getUserNotifications(userId: Long): List<UserNotification> = request {
        client.from("user_notification").select {
            filter { eq("userId", userId) }
            order("createdAt", Order.DESCENDING)
        }.decodeList<UserNotification>()
            .filterNot { it.isDismissed || it.type in setOf("bill_session","bill_card_approval") }
            .let {com.example.myexpenseapp.data.entity.coalesceFinanceNotifications(it)}
    }

    /** Save a notification for the user. */
    suspend fun insertNotification(notification: UserNotification): Long = request {
        insertReturning<UserNotification, NotificationInsert>("user_notification", NotificationInsert(
            notification.userId, notification.type, notification.reportCount, notification.createdAt,
            notification.isRead, notification.title, notification.message
        )).id
    }

    /** Mark notices in this channel as read. */
    internal suspend fun markUserNotificationsRead(userId: Long, channel: com.example.myexpenseapp.data.entity.NotificationChannel) = request {
        check(SupabaseAuthRepository.currentAppUser()?.id == userId)
        client.postgrest.rpc("social_mark_notifications_read_scope", buildJsonObject {
            put("notice_scope", channel.wireValue)
        })
    }

    /** Remove the selected account notification. */
    suspend fun deleteUserNotification(id: Long, userId: Long): Boolean = request {
        val raw=client.from("user_notification").select {filter {eq("userId",userId)}}.decodeList<UserNotification>()
        if(raw.firstOrNull {it.id==id}?.type=="WALLET_TRANSFER") {
            client.from("user_notification").update(buildJsonObject {put("isDismissed",true);put("isRead",true)}) {
                filter {eq("id",id);eq("userId",userId)}
            }
            return@request true
        }
        val ids=com.example.myexpenseapp.data.entity.financeNotificationDeleteIds(raw,id)
        ids.forEach {noticeId->client.from("user_notification").delete {filter {eq("id",noticeId);eq("userId",userId)}}}
        true
    }

    /** Save changes to an existing transaction. */
    suspend fun updateTransaction(transaction: Transaction): Boolean = request {
        val storedTx=transaction.withStoredAmount()
        FinanceConfirmations.run {consent->
            if(!consent.budget)requireBudgetRoom(storedTx,getBudgetsByUser(storedTx.userId),getTransactionsByUser(storedTx.userId))
            client.postgrest.rpc(if(consent.budget)"edit_transaction_confirmed" else "edit_transaction",buildJsonObject {
                put("p_transaction",Json {encodeDefaults=true}.encodeToJsonElement(storedTx))
                if(consent.budget)put("p_continue",true)
            }).decodeList<Transaction>().singleOrNull().also {
                if(it!=null)AchievementNotificationHelper.onTransactionSaved(appContext,this,it)
            }!=null
        }
    }

    /** Add up expenses within the selected period. */
    suspend fun getTotalExpense(userId: Long, start: Long, end: Long): Double = request {
        client.from("transaction_record").select(columns = Columns.list("amount")) {
            filter {
                eq("userId", userId)
                eq("type", TransactionType.EXPENSE.name)
                gte("date", start)
                lte("date", end)
            }
        }.decodeList<ExpenseAmountRow>().sumOf { it.amount }
    }

    /** Add up income within the selected period. */
    suspend fun getTotalIncome(userId: Long, start: Long, end: Long): Double = request {
        client.from("transaction_record").select {
            filter {
                eq("userId", userId)
                eq("type", TransactionType.INCOME.name)
                gte("date", start)
                lte("date", end)
            }
        }.decodeList<Transaction>().sumOf { it.amount }
    }

    /** Load groups the user belongs to. */
    // ---------- Group ----------
    suspend fun getGroupsByUser(userId: Long): List<Group> = request {
        val memberIds = read<GroupMember>("group_member").filter { it.userId == userId }.map { it.groupId }.toSet()
        client.from("group_table").select(columns = Columns.list("id,name,createdBy,createdAt")).decodeList<Group>()
            .filter { it.createdBy == userId || it.id in memberIds }
            .sortedByDescending { it.createdAt }
    }

    /** Create a group with selected members. */
    suspend fun insertGroup(name: String, createdBy: Long, memberUserIds: List<Long>): Long = request {
        val group = insertReturning<Group, GroupInsert>("group_table", GroupInsert(name, createdBy, System.currentTimeMillis()),Columns.list("id,name,createdBy,createdAt"))
        val memberIds = (memberUserIds + createdBy).distinct()
        client.from("group_member").upsert(memberIds.map { GroupMemberInsert(group.id, it) })
        group.id
    }

    /** Save the group's new name. */
    suspend fun updateGroupName(groupId: Long, createdBy: Long, name: String): Boolean = request {
        if (SupabaseAuthRepository.currentAppUser()?.id != createdBy) return@request false
        val cleanName = name.trim()
        require(cleanName.length in 2..80) {
            AppSettings.tr("Use 2 to 80 characters for the group name.", "群组名称请使用 2 至 80 个字符。")
        }
        val updated = client.from("group_table").update(GroupNameUpdate(cleanName)) {
            filter { eq("id", groupId); eq("createdBy", createdBy) }
            select(columns = Columns.list("id,name,createdBy,createdAt"))
        }.decodeList<Group>().singleOrNull()
        updated?.id == groupId && updated.createdBy == createdBy && updated.name == cleanName
    }

    /** Delete the selected group and its shared data. */
    suspend fun deleteGroup(groupId: Long): Boolean = request {
        client.from("group_table").delete {
            filter { eq("id", groupId) }
            select(columns = Columns.list("id,name,createdBy,createdAt"))
        }.decodeList<Group>().isNotEmpty()
    }

    /** Load the group's current members. */
    suspend fun getGroupMembers(groupId: Long): List<AppUser> = request {
        val userIds = read<GroupMember>("group_member").filter { it.groupId == groupId }.map { it.userId }.toSet()
        read<CloudAppUser>("app_user").filter { it.id in userIds }.map(CloudAppUser::toAppUser)
    }

    /** Add selected users to the group. */
    suspend fun addGroupMembers(groupId: Long, userIds: List<Long>) = request {
        client.from("group_member").upsert(userIds.distinct().map { GroupMemberInsert(groupId, it) })
    }

    /** Check whether this member has an outstanding group balance. */
    internal suspend fun memberRemovalBlocked(groupId: Long, userId: Long): Boolean = request {
        client.postgrest.rpc("group_member_removal_blocked", buildJsonObject {
            put("p_group_id", groupId); put("p_user_id", userId)
        }).decodeAs<Boolean>()
    }

    /** Remove the selected group member. */
    suspend fun removeGroupMember(groupId: Long, userId: Long): Boolean = request {
        client.from("group_member").delete {
            filter { eq("groupId", groupId); eq("userId", userId) }
            select()
        }.decodeList<GroupMember>().isNotEmpty()
    }

    /** Save a group expense and each person's share. */
    suspend fun insertGroupExpense(expense: GroupExpense, shares: List<ExpenseShare>): Long = request {
        val created = insertReturning<GroupExpense, GroupExpenseInsert>("group_expense", GroupExpenseInsert(
            expense.groupId, expense.paidBy, expense.amount, expense.description, expense.date, expense.splitType.name
        ))
        val rows = shares.distinctBy { it.userId }.map {
            ExpenseShareInsert(created.id, it.userId, it.amountOwed, it.isSettled)
        }
        if (rows.isNotEmpty()) client.from("expense_share").insert(rows)
        created.id
    }

    /** Load expenses recorded in this group. */
    suspend fun getGroupExpenses(groupId: Long): List<GroupExpense> = request {
        read<GroupExpense>("group_expense").filter { it.groupId == groupId }.sortedByDescending { it.date }
    }

    /** Load the shares for this group expense. */
    suspend fun getExpenseShares(groupExpenseId: Long): List<ExpenseShare> = request {
        read<ExpenseShare>("expense_share").filter { it.groupExpenseId == groupExpenseId }.sortedBy { it.userId }
    }

    /** Update whether the member's share is settled. */
    suspend fun setExpenseShareSettled(groupExpenseId: Long, userId: Long, settled: Boolean): Boolean = request {
        client.from("expense_share").update(ExpenseShareSettledUpdate(settled)) {
            filter { eq("groupExpenseId", groupExpenseId); eq("userId", userId) }
        }
        true
    }

    /** Load the user's recurring bills. */
    // ---------- Recurring Bill ----------
    suspend fun getBillsByUser(userId: Long): List<RecurringBill> = request {
        client.from("recurring_bill").select {
            filter { eq("userId", userId) }
        }.decodeList<RecurringBill>().sortedBy { it.nextDueDate }
    }

    /** Create a recurring bill and schedule its reminder. */
    suspend fun insertBill(bill: RecurringBill): Long = request {
        val storedBill=bill.copy(amount=positiveStoredMoneyAmount(bill.amount))
        BillSchedule.requireFutureReminder(storedBill.nextDueDate)
        insertReturning<RecurringBill, BillInsert>("recurring_bill", BillInsert(
            storedBill.userId, storedBill.name, storedBill.amount, storedBill.categoryId, storedBill.cycleType.name,
            storedBill.dayOfMonth, storedBill.nextDueDate, storedBill.isActive, storedBill.avatar
        )).id
    }

    /** Save bill changes and update its reminder. */
    suspend fun updateBill(bill: RecurringBill): Boolean = request {
        val storedBill=bill.copy(amount=positiveStoredMoneyAmount(bill.amount))
        BillSchedule.requireFutureReminder(storedBill.nextDueDate)
        client.from("recurring_bill").update(BillInsert(
            storedBill.userId, storedBill.name, storedBill.amount, storedBill.categoryId, storedBill.cycleType.name,
            storedBill.dayOfMonth, storedBill.nextDueDate, storedBill.isActive, storedBill.avatar
        )) {
            filter { eq("id", storedBill.id); eq("userId", storedBill.userId) }
            select()
        }.decodeList<RecurringBill>().singleOrNull()?.copy(completionLockedUntil = storedBill.completionLockedUntil) == storedBill
    }

    /** A status change must not overwrite edits made on another device. */
    suspend fun setBillActive(bill: RecurringBill, active: Boolean): RecurringBill? = request {
        val nextDueDate = if (active) BillSchedule.nextDueDate(bill) else bill.nextDueDate
        client.from("recurring_bill").update(BillScheduleUpdate(active, nextDueDate)) {
            filter {
                eq("id", bill.id)
                eq("userId", bill.userId)
                eq("nextDueDate", bill.nextDueDate)
                eq("isActive", bill.isActive)
            }
            select()
        }.decodeList<RecurringBill>().singleOrNull()
    }

    /** Only consume this occurrence once, without overwriting concurrent edits or creating an expense. */
    suspend fun completeBillReminder(bill: RecurringBill): RecurringBill? = request {
        val now = System.currentTimeMillis()
        if (!bill.isActive || now < bill.completionLockedUntil) return@request null
        client.postgrest.rpc("finance_complete_bill_reminder", buildJsonObject {
            put("p_bill_id", bill.id)
            put("p_due_date", bill.nextDueDate)
            put("p_next_due_date", BillSchedule.afterCompletion(bill, now))
            put("p_cycle_type", bill.cycleType.name)
            put("p_day_of_month", bill.dayOfMonth)
        }).decodeList<RecurringBill>().singleOrNull()
    }

    /** Catch up an overdue reminder, without overwriting a concurrent edit or pause. */
    suspend fun advanceBillReminder(
        bill: RecurringBill,
        afterTime: Long = System.currentTimeMillis()
    ): RecurringBill? = request {
        if (!bill.isActive || bill.nextDueDate > afterTime) return@request bill
        client.postgrest.rpc("finance_advance_bill_reminder",buildJsonObject {
            put("p_bill_id",bill.id);put("p_due_date",bill.nextDueDate)
            put("p_next_due_date",BillSchedule.nextDueDate(bill,afterTime))
            put("p_cycle_type",bill.cycleType.name);put("p_day_of_month",bill.dayOfMonth)
        }).decodeList<RecurringBill>().singleOrNull()
    }

    /** Delete the selected recurring bill. */
    suspend fun deleteBill(billId: Long) = request {
        client.from("recurring_bill").delete { filter { eq("id", billId) } }
    }

    companion object {
        @Volatile private var INSTANCE: ExpenseRepository? = null

        /** Get the shared expense repository. */
        fun getInstance(context: Context): ExpenseRepository {
            SupabaseClientProvider.initialize(context)
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ExpenseRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

@Serializable
private data class CloudAppUser(
    val id: Long,
    @SerialName("authUserId") val authUserId: String = "",
    val email: String,
    val name: String = "",
    @SerialName("created_at") val createdAt: Long = 0L
) {
    /** Convert the cloud profile into an app user. */
    fun toAppUser() = AppUser(id, email, "", name, createdAt)
}

@Serializable private data class ExpenseAmountRow(val amount: Double)
@Serializable private data class UserNameUpdate(val name: String)
@Serializable private data class WalletInsert(val userId: Long, val name: String, val balance: Double, val currency: String, val color: String, val isDefault: Boolean)
@Serializable private data class WalletUpdate(val isDefault: Boolean, val name: String, val color: String)
@Serializable private data class WalletSettingsUpdate(val name: String, val color: String, val isDefault: Boolean)
@Serializable private data class WalletBalanceUpdate(val balance: Double)
@Serializable private data class TransactionWalletUpdate(val walletId: Long)
@Serializable private data class CategoryInsert(val userId: Long?, val name: String, val type: String, val icon: String, val color: String)
@Serializable private data class BudgetInsert(val userId: Long, val categoryId: Long?, val amount: Double, val periodMonth: Int, val periodType: String, val startDate: Long, val endDate: Long, val alertThreshold: Double, val timeZoneId: String)
@Serializable private data class SavingsGoalInsert(val userId: Long, val name: String, val targetAmount: Double, val currentAmount: Double, val targetDate: Long, val icon: String, val color: String, val autoSaveIncome: Boolean, val autoSaveAmount: Double)
@Serializable private data class TransactionInsert(
    val walletId: Long,
    val categoryId: Long?,
    val userId: Long,
    val amount: Double,
    val type: String,
    val note: String?,
    val date: Long,
    val receiptImageUri: String?,
    val groupExpenseId: Long?,
    val recurringBillId: Long?
)
@Serializable private data class NotificationInsert(@SerialName("userId") val userId: Long, val type: String, @SerialName("reportCount") val reportCount: Int, @SerialName("createdAt") val createdAt: Long, @SerialName("isRead") val isRead: Boolean, val title: String, val message: String)
@Serializable private data class NotificationReadUpdate(@SerialName("isRead") val isRead: Boolean)
@Serializable private data class FriendRow(@SerialName("userId") val userId: Long, @SerialName("friendId") val friendId: Long)
@Serializable private data class GroupInsert(val name: String, @SerialName("createdBy") val createdBy: Long, @SerialName("createdAt") val createdAt: Long)
@Serializable private data class GroupNameUpdate(val name: String)
@Serializable private data class GroupMemberInsert(@SerialName("groupId") val groupId: Long, @SerialName("userId") val userId: Long, @SerialName("joinedAt") val joinedAt: Long = System.currentTimeMillis())
@Serializable private data class GroupExpenseInsert(@SerialName("groupId") val groupId: Long, @SerialName("paidBy") val paidBy: Long, val amount: Double, val description: String, val date: Long, @SerialName("splitType") val splitType: String)
@Serializable private data class ExpenseShareInsert(@SerialName("groupExpenseId") val groupExpenseId: Long, @SerialName("userId") val userId: Long, @SerialName("amountOwed") val amountOwed: Double, @SerialName("isSettled") val isSettled: Boolean)
@Serializable private data class ExpenseShareSettledUpdate(@SerialName("isSettled") val isSettled: Boolean)
@Serializable private data class BillInsert(@SerialName("userId") val userId: Long, val name: String, val amount: Double, @SerialName("categoryId") val categoryId: Long?, @SerialName("cycleType") val cycleType: String, @SerialName("dayOfMonth") val dayOfMonth: Int, @SerialName("nextDueDate") val nextDueDate: Long, @SerialName("isActive") val isActive: Boolean, val avatar: String)
@Serializable private data class BillScheduleUpdate(@SerialName("isActive") val isActive: Boolean, @SerialName("nextDueDate") val nextDueDate: Long)
