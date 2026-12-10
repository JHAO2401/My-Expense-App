package com.example.myexpenseapp.data.entity

import org.junit.Assert.*
import org.junit.Test

class NotificationChannelTest {
    @org.junit.Test fun splitBillInvitationsAndReadyNoticesBelongToTheBell() {
        for (type in listOf("bill_invite","bill_reply","bill_ready")) {
            val notice=UserNotification(userId=1,type=type,status="pending")
            org.junit.Assert.assertTrue(NotificationChannel.GENERAL.contains(notice))
            org.junit.Assert.assertFalse(NotificationChannel.SOCIAL.contains(notice))
        }
    }

    @Test fun socialRequestsNeverEnterTheGeneralBell() {
        listOf("friend_request","friend_accepted","group_invite","group_accepted").forEach {
            val notice = UserNotification(userId = 1, type = it)
            assertTrue(NotificationChannel.SOCIAL.contains(notice))
            assertFalse(NotificationChannel.GENERAL.contains(notice))
        }
        val reminder = UserNotification(userId = 1, type = "bill_reminder")
        assertTrue(NotificationChannel.GENERAL.contains(reminder))
        assertFalse(NotificationChannel.SOCIAL.contains(reminder))
    }
    @Test fun pendingRequestsKeepTheirRedDotUntilHandledWhileReadResultsClearIt() {
        val pending = UserNotification(userId = 1, type = "friend_request", isRead = true, status = "pending")
        assertTrue(NotificationChannel.SOCIAL.hasAttention(listOf(pending)))
        assertFalse(NotificationChannel.GENERAL.hasAttention(listOf(pending)))
        assertFalse(NotificationChannel.SOCIAL.hasAttention(listOf(pending.copy(status = "accepted"))))
        assertTrue(NotificationChannel.SOCIAL.hasAttention(listOf(pending.copy(status = "accepted",isRead = false))))
    }
}
