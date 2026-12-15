package com.example.myexpenseapp.data.preferences

import android.content.Context
import com.example.myexpenseapp.data.chat.GroupChatReadState
import com.example.myexpenseapp.data.entity.GroupExpense
import com.example.myexpenseapp.data.entity.Group

/** Per-account read markers and list-visibility preferences. Financial records remain in Supabase. */
internal class GroupActivityReadState(context: Context, private val userId: Long) : GroupChatReadState {
    private val prefs = context.applicationContext.getSharedPreferences("group_activity_$userId", Context.MODE_PRIVATE)

    /** Read the last seen group chat revision. */
    override fun readRevision(groupId: Long): Long = prefs.getLong("chat_$groupId", 0L)

    /** Save the latest group chat revision as read. */
    override fun markRead(groupId: Long, revision: Long) {
        if (revision > readRevision(groupId)) prefs.edit().putLong("chat_$groupId", revision).apply()
    }

    /** Check for unseen bills in this group. */
    fun hasUnreadBills(groupId: Long, expenses: List<GroupExpense>): Boolean {
        return unreadBillCount(groupId,expenses)>0
    }
    /** Count unseen bills in this group. */
    fun unreadBillCount(groupId: Long,expenses: List<GroupExpense>): Int {
        val seen=prefs.getStringSet("bills_$groupId",emptySet()).orEmpty()
        val hidden = hiddenSharedBillIds(groupId)
        return expenses.distinctBy {it.id}.count {it.id>0 && it.paidBy!=userId && it.id.toString() !in seen && it.id !in hidden}
    }

    /** Load shared bills hidden by this user. */
    fun hiddenSharedBillIds(groupId: Long): Set<Long> =
        prefs.getStringSet("hidden_bills_$groupId", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    /** A group owner removes only their own list entry. Supabase records and member balances stay intact. */
    fun hideSharedBill(group: Group, expense: GroupExpense): Boolean {
        require(group.createdBy == userId && expense.groupId == group.id && expense.id > 0)
        val hidden = hiddenSharedBillIds(group.id)
        if (expense.id in hidden) return false
        prefs.edit().putStringSet("hidden_bills_${group.id}", (hidden + expense.id).map { it.toString() }.toSet()).apply()
        return true
    }

    /** Mark the group's current bills as seen. */
    fun markBillsRead(groupId: Long, expenses: List<GroupExpense>): Boolean {
        val seen = prefs.getStringSet("bills_$groupId", emptySet()).orEmpty()
        val updated = seen + expenses.filter { it.id > 0 }.map { it.id.toString() }
        if (updated == seen) return false
        prefs.edit().putStringSet("bills_$groupId", updated).apply()
        return true
    }
}
