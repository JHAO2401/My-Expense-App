package com.example.myexpenseapp.data.repository

import com.example.myexpenseapp.data.entity.SplitBillInvitation

/** Define split bill invitation operations. */
internal interface SplitInvitationService {
    /** Load invitations for this split bill. */
    suspend fun invitations(billId: String): List<SplitBillInvitation>
    /** Invite a person to the split bill. */
    suspend fun invite(billId: String, friendId: Long, title: String)
    /** Remove one split bill invitation. */
    suspend fun removeInvitation(billId: String, friendId: Long)
    /** Cancel the bill's outstanding invitations. */
    suspend fun cancelInvitations(billId: String)
    /** Send a reminder about this split bill. */
    suspend fun remind(billId: String, userId: Long, title: String, groupId: Long?) {
        error("Split bill reminders are unavailable.")
    }
}
