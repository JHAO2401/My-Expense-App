package com.example.myexpenseapp.data.repository

import com.example.myexpenseapp.data.entity.SplitBillInvitation

internal interface SplitInvitationService {
    suspend fun invitations(billId: String): List<SplitBillInvitation>
    suspend fun invite(billId: String, friendId: Long, title: String)
    suspend fun removeInvitation(billId: String, friendId: Long)
    suspend fun cancelInvitations(billId: String)
    suspend fun remind(billId: String, userId: Long, title: String, groupId: Long?) {
        error("Split bill reminders are unavailable.")
    }
}
