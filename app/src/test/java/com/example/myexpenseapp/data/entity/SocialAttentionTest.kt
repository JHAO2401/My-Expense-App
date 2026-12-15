package com.example.myexpenseapp.data.entity

import org.junit.Assert.*
import org.junit.Test

class SocialAttentionTest {
    @Test fun socialTabsAndSplitNotificationsRemainIndependent() {
        val notices=listOf(UserNotification(1,7,"friend_request",status="pending",isRead=true),
            UserNotification(2,7,"bill_reminder",isRead=false),UserNotification(3,7,"group_invite",status="pending"))
        assertEquals(SocialAttention(true,true,true),SocialAttention.from(notices))
        assertEquals(SocialAttention(false,true,false),SocialAttention.from(notices.take(1)))
    }
    @Test fun countsEachUnreadMessageBillAndNoticeOnce() {
        val notice=UserNotification(1,7,"friend_request",status="pending",isRead=true)
        val state=SocialAttention.from(listOf(notice,notice,UserNotification(2,7,"group_invite",status="pending")),
            mapOf(-10L to 3,8L to 4),unreadGroupBillCount=2)
        assertEquals(6,state.groupCount);assertEquals(5,state.friendCount)
        assertTrue(SocialAttention.from(emptyList(),unreadGroupBillCount=2).groups)
        assertEquals(1,NotificationChannel.SOCIAL.attentionCount(listOf(notice,notice)))
        assertEquals(0,NotificationChannel.SOCIAL.attentionCount(listOf(notice.copy(isDismissed=true))))
    }
    @Test fun hiddenInternalRowsNeverLightSplitAndReadNoticesClearTheirDots() {
        val notices=listOf(UserNotification(1,7,"bill_session"),UserNotification(2,7,"bill_card_approval"),
            UserNotification(3,7,"bill_ready",isRead=true),UserNotification(4,7,"friend_accepted",isDismissed=true))
        assertEquals(SocialAttention(false,false,false),SocialAttention.from(notices))
    }
    @Test fun unreadChatsAndSharedBillsReachTheCorrectSocialTab() {
        assertEquals(SocialAttention(true,false,false),SocialAttention.from(emptyList(),mapOf(-10L to 1)))
        assertEquals(SocialAttention(false,true,false,friendCount=2),SocialAttention.from(emptyList(),mapOf(8L to 2)))
        assertTrue(SocialAttention.from(emptyList(),unreadGroupBills=true).groups)
    }
}
