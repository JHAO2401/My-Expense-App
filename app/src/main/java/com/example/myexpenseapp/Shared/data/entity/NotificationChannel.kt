package com.example.myexpenseapp.data.entity

/** Group account notices by their purpose. */
internal enum class NotificationChannel(val wireValue: String) {
    GENERAL("general"), SOCIAL("social");

    /** Check whether this notice belongs to the channel. */
    fun contains(notice: UserNotification): Boolean =
        (notice.type in socialTypes) == (this == SOCIAL)

    /** Count notices that need the user's attention. */
    fun attentionCount(notices: List<UserNotification>): Int=notices.distinctBy {it.id}.count {
        !it.isDismissed && contains(it) && (!it.isRead || (this==SOCIAL && it.status=="pending"))
    }
    /** Check for notices that need the user's attention. */
    fun hasAttention(notices: List<UserNotification>): Boolean=attentionCount(notices)>0

    companion object {
        private val socialTypes = setOf("friend_request", "friend_accepted", "group_invite", "group_accepted")
    }
}
