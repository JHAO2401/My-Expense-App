package com.example.myexpenseapp.data.entity

/** Store counts of social activity needing attention. */
internal data class SocialAttention(val groups: Boolean,val friends: Boolean,val splits: Boolean,
    val groupCount: Int = if(groups)1 else 0,val friendCount: Int = if(friends)1 else 0,val splitCount: Int = if(splits)1 else 0) {
    companion object {
        /** Create this value from the loaded data. */
        fun from(notices: List<UserNotification>, unreadChats: Map<Long, Int> = emptyMap(),
            unreadGroupBills: Boolean = false,unreadGroupBillCount: Int = if(unreadGroupBills)1 else 0): SocialAttention {
            val active=notices.distinctBy {it.id}.filter {!it.isDismissed && (!it.isRead || it.status=="pending")}
            val groupCount=unreadChats.filterKeys {it<0}.values.sumOf {it.coerceAtLeast(0)}+unreadGroupBillCount.coerceAtLeast(0)+
                active.count {it.type in setOf("group_invite","group_accepted")}
            val friendCount=unreadChats.filterKeys {it>0}.values.sumOf {it.coerceAtLeast(0)}+
                active.count {it.type in setOf("friend_request","friend_accepted")}
            val splitCount=active.count {it.type.startsWith("bill_") && it.type !in setOf("bill_session","bill_card_approval")}
            return SocialAttention(
                groups=groupCount>0,
                friends=friendCount>0,
                splits=splitCount>0,groupCount=groupCount,friendCount=friendCount,splitCount=splitCount
            )
        }
    }
}
