package com.example.myexpenseapp.data.repository

import android.content.Context
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Budget
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.ExpenseShare
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.data.entity.GroupExpense
import com.example.myexpenseapp.data.entity.GroupMember
import com.example.myexpenseapp.data.entity.LoginResult
import com.example.myexpenseapp.data.entity.RecurringBill
import com.example.myexpenseapp.data.entity.SavingsGoal
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionReportResult
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.entity.UserRole
import com.example.myexpenseapp.data.entity.Wallet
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

    private suspend fun <T> request(block: suspend () -> T): T = block()

    private suspend inline fun <reified T> read(table: String): List<T> =
        client.from(table).select().decodeList<T>()

    private suspend inline fun <reified T, reified V : Any> insertReturning(table: String, value: V): T =
        client.from(table).insert<V>(values = listOf(value)) { select() }.decodeList<T>().single()

    private suspend fun updateUserRow(userId: Long, isActive: Boolean? = null, role: String? = null, name: String? = null) {
        when {
            name != null -> client.from("app_user").update(UserNameUpdate(name)) { filter { eq("id", userId) } }
            role != null -> client.from("app_user").update(UserRoleUpdate(role)) { filter { eq("id", userId) } }
            isActive != null -> client.from("app_user").update(UserActiveUpdate(isActive)) { filter { eq("id", userId) } }
        }
    }

    // ---------- User ----------
    suspend fun getUserByEmail(email: String): AppUser? = request {
        client.postgrest.rpc("find_active_app_user_by_email", buildJsonObject { put("lookup_email", email.trim()) })
            .decodeList<CloudAppUser>()
            .firstOrNull()
            ?.toAppUser()
    }

    suspend fun getUserById(id: Long): AppUser? = request {
        read<CloudAppUser>("app_user").firstOrNull { it.id == id }?.toAppUser()
    }

    suspend fun updateUserPassword(userId: Long, currentPassword: String, newPassword: String): Boolean = request {
        val current = SupabaseAuthRepository.currentAppUser()
        if (current?.id != userId) return@request false
        SupabaseAuthRepository.updatePassword(currentPassword, newPassword)
        true
    }

    suspend fun updateUserProfile(userId: Long, name: String): Boolean = request {
        updateUserRow(userId, name = name)
        getUserById(userId)?.name == name
    }

    /** Password authentication is performed by SupabaseAuthRepository from the login screen. */
    suspend fun validateLogin(email: String, password: String): AppUser? = null

    suspend fun authenticateLogin(email: String, password: String): LoginResult =
        LoginResult(accountFound = getUserByEmail(email) != null)

    /** Auth accounts must be created through Supabase Auth, never by inserting a profile row. */
    suspend fun insertUser(user: AppUser): Long =
        error("Create the account through Supabase Auth; the profile row is created automatically.")

    suspend fun getUserCount(): Int = request { read<CloudAppUser>("app_user").size }
    suspend fun getTransactionCount(): Int = request { read<Transaction>("transaction_record").size }
    suspend fun getGroupCount(): Int = request { read<Group>("group_table").size }

    suspend fun getAllUsers(): List<AppUser> = request {
        read<CloudAppUser>("app_user").map(CloudAppUser::toAppUser).sortedBy { it.name.lowercase() }
    }

    suspend fun getFriendsByUser(userId: Long): List<AppUser> = request {
        val friendIds = read<FriendRow>("user_friend")
            .filter { it.userId == userId }
            .map { it.friendId }
            .toSet()
        read<CloudAppUser>("app_user")
            .filter { it.id in friendIds && it.role == UserRole.USER.name && it.isActive }
            .map(CloudAppUser::toAppUser)
            .sortedBy { it.name.lowercase() }
    }

    suspend fun addFriend(userId: Long, friendId: Long): Boolean = request {
        if (userId == friendId) return@request false
        client.from("user_friend").upsert(FriendRow(userId, friendId))
        true
    }

    suspend fun removeFriend(userId: Long, friendId: Long) = request {
        client.from("user_friend").delete { filter { eq("userId", userId); eq("friendId", friendId) } }
        client.from("user_friend").delete { filter { eq("userId", friendId); eq("friendId", userId) } }
    }

    suspend fun updateUserStatus(userId: Long, isActive: Boolean) = request {
        updateUserRow(userId, isActive = isActive)
    }

    suspend fun updateUserRole(userId: Long, role: UserRole) = request {
        updateUserRow(userId, role = role.name)
    }

    suspend fun deleteUser(userId: Long) = request {
        client.from("app_user").delete { filter { eq("id", userId) } }
    }

    // ---------- Wallet ----------
    suspend fun getWalletsByUser(userId: Long): List<Wallet> = request {
        client.from("wallet").select {
            filter { eq("userId", userId) }
        }.decodeList<Wallet>()
            .map { wallet -> wallet.copy(includeSavingsInBalance = AppSettings.walletIncludesSavings(appContext, wallet.id)) }
            .sortedWith(compareByDescending<Wallet> { it.isDefault }.thenBy { it.name })
    }

    suspend fun getDefaultWallet(userId: Long): Wallet? = getWalletsByUser(userId).firstOrNull { it.isDefault }

    suspend fun insertWallet(wallet: Wallet): Long = request {
        val id = insertReturning<Wallet, WalletInsert>("wallet", WalletInsert(wallet.userId, wallet.name, wallet.balance, wallet.currency, wallet.color, wallet.isDefault)).id
        AppSettings.setWalletIncludesSavings(appContext, id, wallet.includeSavingsInBalance)
        id
    }

    suspend fun updateWallet(wallet: Wallet): Boolean = request {
        if (wallet.isDefault) {
            read<Wallet>("wallet").filter { it.userId == wallet.userId && it.id != wallet.id && it.isDefault }
                .forEach { other -> client.from("wallet").update(WalletUpdate(isDefault = false, name = other.name, color = other.color)) { filter { eq("id", other.id); eq("userId", wallet.userId) } } }
        }
        client.from("wallet").update(WalletSettingsUpdate(wallet.name, wallet.color, wallet.isDefault)) { filter { eq("id", wallet.id); eq("userId", wallet.userId) } }
        AppSettings.setWalletIncludesSavings(appContext, wallet.id, wallet.includeSavingsInBalance)
        true
    }

    suspend fun deleteWallet(walletId: Long, userId: Long): Boolean = request {
        val wallets = read<Wallet>("wallet").filter { it.userId == userId }
        val source = wallets.firstOrNull { it.id == walletId } ?: return@request false
        val related = read<Transaction>("transaction_record").filter { it.walletId == walletId && it.userId == userId }
        val destination = wallets.firstOrNull { it.id != walletId }
        if (related.isNotEmpty() && destination == null) return@request false
        if (destination != null) {
            related.forEach { tx -> client.from("transaction_record").update(TransactionWalletUpdate(destination.id)) { filter { eq("id", tx.id) } } }
            if (related.isNotEmpty()) {
                client.from("wallet").update(WalletBalanceAndDefaultUpdate(destination.balance + source.balance, source.isDefault || destination.isDefault)) {
                    filter { eq("id", destination.id); eq("userId", userId) }
                }
            }
        }
        client.from("wallet").delete { filter { eq("id", walletId); eq("userId", userId) } }
        true
    }

    suspend fun updateWalletBalance(walletId: Long, newBalance: Double) = request {
        client.from("wallet").update(WalletBalanceUpdate(newBalance)) { filter { eq("id", walletId) } }
    }

    // ---------- Category ----------
    suspend fun getCategories(userId: Long, type: String): List<Category> = request {
        client.from("category").select {
            filter { eq("type", type) }
        }.decodeList<Category>()
            .filter { it.userId == null || it.userId == userId }
            .sortedBy { it.name.lowercase() }
    }

    suspend fun getCategoriesForUser(userId: Long): List<Category> = request {
        read<Category>("category")
            .filter { it.userId == null || it.userId == userId }
            .sortedBy { it.name.lowercase() }
    }

    suspend fun getCategoryById(id: Long): Category? = request { read<Category>("category").firstOrNull { it.id == id } }

    suspend fun insertCategory(category: Category): Long = request {
        insertReturning<Category, CategoryInsert>("category", CategoryInsert(category.userId, category.name, category.type.name, category.icon, category.color)).id
    }

    suspend fun updateCategory(category: Category): Boolean = request {
        val ownerId = category.userId ?: return@request false
        client.from("category").update(category) { filter { eq("id", category.id); eq("userId", ownerId) } }
        true
    }

    suspend fun deleteCategory(categoryId: Long, userId: Long): Boolean = request {
        client.from("category").delete { filter { eq("id", categoryId); eq("userId", userId) } }
        true
    }

    // ---------- Budget ----------
    suspend fun getBudgetsByUser(userId: Long): List<Budget> = request {
        client.from("budget").select {
            filter { eq("userId", userId) }
        }.decodeList<Budget>().sortedByDescending { it.periodMonth }
    }

    suspend fun insertBudget(budget: Budget): Long = request {
        insertReturning<Budget, BudgetInsert>("budget", BudgetInsert(budget.userId, budget.categoryId, budget.amount, budget.periodMonth, budget.periodType.name, budget.startDate, budget.endDate, budget.alertThreshold)).id
    }

    suspend fun updateBudget(budget: Budget): Boolean = request {
        client.from("budget").update(budget) { filter { eq("id", budget.id); eq("userId", budget.userId) } }
        true
    }

    suspend fun deleteBudget(id: Long, userId: Long): Boolean = request {
        client.from("budget").delete { filter { eq("id", id); eq("userId", userId) } }
        true
    }

    // ---------- Savings Goal ----------
    suspend fun getSavingsGoalsByUser(userId: Long): List<SavingsGoal> = request {
        client.from("savings_goal").select {
            filter { eq("userId", userId) }
        }.decodeList<SavingsGoal>().sortedBy { it.targetDate }
    }

    suspend fun insertSavingsGoal(goal: SavingsGoal): Long = request {
        insertReturning<SavingsGoal, SavingsGoalInsert>("savings_goal", SavingsGoalInsert(goal.userId, goal.name, goal.targetAmount, goal.currentAmount, goal.targetDate, goal.icon, goal.color, goal.autoSaveIncome, goal.autoSaveAmount)).id
    }

    suspend fun updateSavingsGoal(goal: SavingsGoal): Boolean = request {
        client.from("savings_goal").update(goal) { filter { eq("id", goal.id); eq("userId", goal.userId) } }
        true
    }

    suspend fun contributeToSavingsGoal(goalId: Long, userId: Long, walletId: Long, amount: Double): SavingsGoal? = request {
        if (amount <= 0.0) return@request null
        val goal = getSavingsGoalsByUser(userId).firstOrNull { it.id == goalId } ?: return@request null
        val wallet = getWalletsByUser(userId).firstOrNull { it.id == walletId } ?: return@request null
        if (wallet.balance + 0.000001 < amount) return@request null
        val updated = goal.copy(currentAmount = goal.currentAmount + amount)
        updateSavingsGoal(updated)
        updateWalletBalance(walletId, wallet.balance - amount)
        updated
    }

    suspend fun deleteSavingsGoal(id: Long, userId: Long): Boolean = request {
        client.from("savings_goal").delete { filter { eq("id", id); eq("userId", userId) } }
        true
    }

    // ---------- Transaction ----------
    suspend fun insertTransaction(tx: Transaction): Long {
        val id = request {
            val created = insertReturning<Transaction, TransactionInsert>("transaction_record", TransactionInsert(
                tx.walletId, tx.categoryId, tx.userId, tx.amount, tx.type.name, tx.note, tx.date, tx.receiptImageUri
            ))
            val wallet = getWalletsByUser(tx.userId).firstOrNull { it.id == tx.walletId }
            if (wallet != null) {
                var newBalance = if (tx.type == TransactionType.INCOME) wallet.balance + tx.amount else wallet.balance - tx.amount
                if (tx.type == TransactionType.INCOME && tx.amount > 0) {
                    var remainingIncome = tx.amount
                    var saved = 0.0
                    getSavingsGoalsByUser(tx.userId).filter { it.autoSaveIncome && it.autoSaveAmount > 0 }
                        .forEach { goal ->
                            if (remainingIncome > 0) {
                                val amountToSave = minOf(goal.autoSaveAmount, (goal.targetAmount - goal.currentAmount).coerceAtLeast(0.0), remainingIncome)
                                if (amountToSave > 0) {
                                    updateSavingsGoal(goal.copy(currentAmount = goal.currentAmount + amountToSave))
                                    remainingIncome -= amountToSave
                                    saved += amountToSave
                                }
                            }
                        }
                    newBalance -= saved
                }
                updateWalletBalance(wallet.id, newBalance)
            }
            created.id
        }
        if (id > 0L && tx.type == TransactionType.EXPENSE) {
            AchievementNotificationHelper.onExpenseAdded(appContext, this, tx.copy(id = id))
        }
        return id
    }

    suspend fun getTransactionsByUser(userId: Long): List<Transaction> = request {
        client.from("transaction_record").select {
            filter { eq("userId", userId) }
            order("date", Order.DESCENDING)
        }.decodeList<Transaction>()
    }

    suspend fun getRecentTransactionsByUser(userId: Long, limit: Long = 5): List<Transaction> = request {
        client.from("transaction_record").select {
            filter { eq("userId", userId) }
            order("date", Order.DESCENDING)
            limit(limit)
        }.decodeList<Transaction>()
    }

    suspend fun getAllTransactions(): List<Transaction> = request {
        read<Transaction>("transaction_record").sortedByDescending { it.date }
    }

    suspend fun deleteTransaction(id: Long) = request {
        val tx = read<Transaction>("transaction_record").firstOrNull { it.id == id } ?: return@request
        client.from("transaction_record").delete { filter { eq("id", id) } }
        val wallet = getWalletsByUser(tx.userId).firstOrNull { it.id == tx.walletId }
        if (wallet != null) {
            val restored = if (tx.type == TransactionType.INCOME) wallet.balance - tx.amount else wallet.balance + tx.amount
            updateWalletBalance(wallet.id, restored)
        }
    }

    suspend fun getAdminHiddenTransactionIds(adminUserId: Long): Set<Long> = request {
        read<AdminHiddenTransactionRow>("admin_hidden_transaction")
            .filter { it.adminId == adminUserId }.map { it.transactionId }.toSet()
    }

    suspend fun hideTransactionFromAdmin(transactionId: Long, adminUserId: Long): Boolean = request {
        client.from("admin_hidden_transaction").upsert(AdminHiddenTransactionRow(adminUserId, transactionId))
        true
    }

    suspend fun deleteAdminOwnTransaction(transactionId: Long, adminUserId: Long): Boolean = request {
        val tx = read<Transaction>("transaction_record").firstOrNull { it.id == transactionId } ?: return@request false
        if (tx.userId != adminUserId) return@request false
        deleteTransaction(transactionId)
        true
    }

    suspend fun reportIllegalTransaction(transactionId: Long, reportedBy: Long): TransactionReportResult? = request {
        val tx = read<Transaction>("transaction_record").firstOrNull { it.id == transactionId } ?: return@request null
        val reportUser = getUserById(tx.userId) ?: return@request null
        val reporter = getUserById(reportedBy) ?: return@request null
        if (reporter.role != UserRole.ADMIN || reportUser.role != UserRole.USER) return@request null

        val reports = read<TransactionReportRow>("transaction_report")
        val already = reports.any { it.transactionId == transactionId }
        if (!already) {
            client.from("transaction_report").insert(TransactionReportInsert(transactionId, tx.userId, reportedBy))
        }
        val count = (reports.count { it.userId == tx.userId } + if (already) 0 else 1)
        val blocked = count >= 3
        if (!already) {
            insertNotification(UserNotification(userId = tx.userId, type = "TRANSACTION_REPORTED", reportCount = count))
            if (blocked && reportUser.isActive) {
                updateUserStatus(tx.userId, false)
                insertNotification(UserNotification(userId = tx.userId, type = "ACCOUNT_BLOCKED", reportCount = count))
                getAllUsers().filter { it.role == UserRole.ADMIN }.forEach { admin ->
                    insertNotification(UserNotification(userId = admin.id, type = "ADMIN_ACCOUNT_BLOCKED", reportCount = count, title = "Account blocked", message = "User ${reportUser.name} was blocked after repeated transaction reports."))
                }
            }
        }
        TransactionReportResult(tx.userId, count, blocked, already)
    }

    suspend fun getUserNotifications(userId: Long): List<UserNotification> = request {
        client.from("user_notification").select {
            filter { eq("userId", userId) }
            order("createdAt", Order.DESCENDING)
        }.decodeList<UserNotification>()
            .sortedByDescending { it.id }
    }

    suspend fun insertNotification(notification: UserNotification): Long = request {
        insertReturning<UserNotification, NotificationInsert>("user_notification", NotificationInsert(
            notification.userId, notification.type, notification.reportCount, notification.createdAt,
            notification.isRead, notification.title, notification.message
        )).id
    }

    suspend fun markUserNotificationsRead(userId: Long) = request {
        client.from("user_notification").update(NotificationReadUpdate(true)) {
            filter { eq("userId", userId); eq("isRead", false) }
        }
    }

    suspend fun deleteUserNotification(id: Long, userId: Long): Boolean = request {
        client.from("user_notification").delete { filter { eq("id", id); eq("userId", userId) } }
        true
    }

    suspend fun updateTransaction(transaction: Transaction): Boolean = request {
        val old = read<Transaction>("transaction_record").firstOrNull { it.id == transaction.id } ?: return@request false
        getWalletsByUser(old.userId).firstOrNull { it.id == old.walletId }?.let { wallet ->
            val balance = if (old.type == TransactionType.INCOME) wallet.balance - old.amount else wallet.balance + old.amount
            updateWalletBalance(wallet.id, balance)
        }
        client.from("transaction_record").update(transaction) { filter { eq("id", transaction.id); eq("userId", transaction.userId) } }
        val wallet = getWalletsByUser(transaction.userId).firstOrNull { it.id == transaction.walletId } ?: return@request false
        val balance = if (transaction.type == TransactionType.INCOME) wallet.balance + transaction.amount else wallet.balance - transaction.amount
        updateWalletBalance(wallet.id, balance)
        true
    }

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

    // ---------- Group ----------
    suspend fun getAllGroups(): List<Group> = request { read<Group>("group_table").sortedByDescending { it.createdAt } }

    suspend fun getGroupsByUser(userId: Long): List<Group> = request {
        val memberIds = read<GroupMember>("group_member").filter { it.userId == userId }.map { it.groupId }.toSet()
        read<Group>("group_table").filter { !it.isBlocked && (it.createdBy == userId || it.id in memberIds) }
            .sortedByDescending { it.createdAt }
    }

    suspend fun insertGroup(name: String, createdBy: Long, memberUserIds: List<Long>): Long = request {
        val group = insertReturning<Group, GroupInsert>("group_table", GroupInsert(name, createdBy, System.currentTimeMillis()))
        val memberIds = (memberUserIds + createdBy).distinct()
        client.from("group_member").upsert(memberIds.map { GroupMemberInsert(group.id, it) })
        group.id
    }

    suspend fun updateGroupName(groupId: Long, createdBy: Long, name: String): Boolean = request {
        client.from("group_table").update(GroupNameUpdate(name)) {
            filter { eq("id", groupId); eq("createdBy", createdBy) }
        }
        true
    }

    suspend fun updateGroupBlocked(groupId: Long, isBlocked: Boolean): Boolean = request {
        client.from("group_table").update(GroupBlockedUpdate(isBlocked)) { filter { eq("id", groupId) } }
        true
    }

    suspend fun deleteGroup(groupId: Long) = request {
        client.from("group_table").delete { filter { eq("id", groupId) } }
    }

    suspend fun getGroupMembers(groupId: Long): List<AppUser> = request {
        val userIds = read<GroupMember>("group_member").filter { it.groupId == groupId }.map { it.userId }.toSet()
        read<CloudAppUser>("app_user").filter { it.id in userIds }.map(CloudAppUser::toAppUser)
    }

    suspend fun addGroupMembers(groupId: Long, userIds: List<Long>) = request {
        client.from("group_member").upsert(userIds.distinct().map { GroupMemberInsert(groupId, it) })
    }

    suspend fun removeGroupMember(groupId: Long, userId: Long): Boolean = request {
        client.from("group_member").delete { filter { eq("groupId", groupId); eq("userId", userId) } }
        true
    }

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

    suspend fun getGroupExpenses(groupId: Long): List<GroupExpense> = request {
        read<GroupExpense>("group_expense").filter { it.groupId == groupId }.sortedByDescending { it.date }
    }

    suspend fun getExpenseShares(groupExpenseId: Long): List<ExpenseShare> = request {
        read<ExpenseShare>("expense_share").filter { it.groupExpenseId == groupExpenseId }.sortedBy { it.userId }
    }

    suspend fun setExpenseShareSettled(groupExpenseId: Long, userId: Long, settled: Boolean): Boolean = request {
        client.from("expense_share").update(ExpenseShareSettledUpdate(settled)) {
            filter { eq("groupExpenseId", groupExpenseId); eq("userId", userId) }
        }
        true
    }

    // ---------- Recurring Bill ----------
    suspend fun getBillsByUser(userId: Long): List<RecurringBill> = request {
        client.from("recurring_bill").select {
            filter { eq("userId", userId) }
        }.decodeList<RecurringBill>().sortedBy { it.nextDueDate }
    }

    suspend fun insertBill(bill: RecurringBill): Long = request {
        insertReturning<RecurringBill, BillInsert>("recurring_bill", BillInsert(
            bill.userId, bill.name, bill.amount, bill.categoryId, bill.cycleType.name,
            bill.dayOfMonth, bill.nextDueDate, bill.isActive, bill.avatar
        )).id
    }

    suspend fun updateBill(bill: RecurringBill): Boolean = request {
        client.from("recurring_bill").update(BillActiveUpdate(bill.isActive)) {
            filter { eq("id", bill.id); eq("userId", bill.userId) }
        }
        client.from("recurring_bill").select {
            filter { eq("id", bill.id); eq("userId", bill.userId) }
        }.decodeList<RecurringBill>().firstOrNull()?.isActive == bill.isActive
    }

    suspend fun deleteBill(billId: Long) = request {
        client.from("recurring_bill").delete { filter { eq("id", billId) } }
    }

    companion object {
        @Volatile private var INSTANCE: ExpenseRepository? = null

        fun getInstance(context: Context): ExpenseRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: ExpenseRepository(context.applicationContext).also { INSTANCE = it }
            }
    }
}

@Serializable
private data class CloudAppUser(
    val id: Long,
    @SerialName("authUserId") val authUserId: String = "",
    val email: String,
    val name: String = "",
    val role: String = "USER",
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("failed_login_attempts") val failedLoginAttempts: Int = 0,
    @SerialName("created_at") val createdAt: Long = 0L
) {
    fun toAppUser() = AppUser(id, email, "", name, runCatching { UserRole.valueOf(role) }.getOrDefault(UserRole.USER), isActive, createdAt, failedLoginAttempts)
}

@Serializable private data class ExpenseAmountRow(val amount: Double)
@Serializable private data class UserNameUpdate(val name: String)
@Serializable private data class UserRoleUpdate(val role: String)
@Serializable private data class UserActiveUpdate(@SerialName("is_active") val isActive: Boolean)
@Serializable private data class WalletInsert(val userId: Long, val name: String, val balance: Double, val currency: String, val color: String, val isDefault: Boolean)
@Serializable private data class WalletUpdate(val isDefault: Boolean, val name: String, val color: String)
@Serializable private data class WalletSettingsUpdate(val name: String, val color: String, val isDefault: Boolean)
@Serializable private data class WalletBalanceUpdate(val balance: Double)
@Serializable private data class WalletBalanceAndDefaultUpdate(val balance: Double, @SerialName("isDefault") val isDefault: Boolean)
@Serializable private data class TransactionWalletUpdate(val walletId: Long)
@Serializable private data class CategoryInsert(val userId: Long?, val name: String, val type: String, val icon: String, val color: String)
@Serializable private data class BudgetInsert(val userId: Long, val categoryId: Long?, val amount: Double, val periodMonth: Int, val periodType: String, val startDate: Long, val endDate: Long, val alertThreshold: Double)
@Serializable private data class SavingsGoalInsert(val userId: Long, val name: String, val targetAmount: Double, val currentAmount: Double, val targetDate: Long, val icon: String, val color: String, val autoSaveIncome: Boolean, val autoSaveAmount: Double)
@Serializable private data class TransactionInsert(val walletId: Long, val categoryId: Long?, val userId: Long, val amount: Double, val type: String, val note: String?, val date: Long, val receiptImageUri: String?)
@Serializable private data class AdminHiddenTransactionRow(@SerialName("adminId") val adminId: Long, @SerialName("transactionId") val transactionId: Long)
@Serializable private data class TransactionReportRow(@SerialName("transactionId") val transactionId: Long, @SerialName("userId") val userId: Long, @SerialName("reportedBy") val reportedBy: Long, @SerialName("reportedAt") val reportedAt: Long = 0L)
@Serializable private data class TransactionReportInsert(@SerialName("transactionId") val transactionId: Long, @SerialName("userId") val userId: Long, @SerialName("reportedBy") val reportedBy: Long)
@Serializable private data class NotificationInsert(@SerialName("userId") val userId: Long, val type: String, @SerialName("reportCount") val reportCount: Int, @SerialName("createdAt") val createdAt: Long, @SerialName("isRead") val isRead: Boolean, val title: String, val message: String)
@Serializable private data class NotificationReadUpdate(@SerialName("isRead") val isRead: Boolean)
@Serializable private data class FriendRow(@SerialName("userId") val userId: Long, @SerialName("friendId") val friendId: Long)
@Serializable private data class GroupInsert(val name: String, @SerialName("createdBy") val createdBy: Long, @SerialName("createdAt") val createdAt: Long)
@Serializable private data class GroupNameUpdate(val name: String)
@Serializable private data class GroupBlockedUpdate(@SerialName("isBlocked") val isBlocked: Boolean)
@Serializable private data class GroupMemberInsert(@SerialName("groupId") val groupId: Long, @SerialName("userId") val userId: Long, @SerialName("joinedAt") val joinedAt: Long = System.currentTimeMillis())
@Serializable private data class GroupExpenseInsert(@SerialName("groupId") val groupId: Long, @SerialName("paidBy") val paidBy: Long, val amount: Double, val description: String, val date: Long, @SerialName("splitType") val splitType: String)
@Serializable private data class ExpenseShareInsert(@SerialName("groupExpenseId") val groupExpenseId: Long, @SerialName("userId") val userId: Long, @SerialName("amountOwed") val amountOwed: Double, @SerialName("isSettled") val isSettled: Boolean)
@Serializable private data class ExpenseShareSettledUpdate(@SerialName("isSettled") val isSettled: Boolean)
@Serializable private data class BillInsert(@SerialName("userId") val userId: Long, val name: String, val amount: Double, @SerialName("categoryId") val categoryId: Long?, @SerialName("cycleType") val cycleType: String, @SerialName("dayOfMonth") val dayOfMonth: Int, @SerialName("nextDueDate") val nextDueDate: Long, @SerialName("isActive") val isActive: Boolean, val avatar: String)
@Serializable private data class BillActiveUpdate(@SerialName("isActive") val isActive: Boolean)
