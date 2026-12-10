package com.example.myexpenseapp.data.entity

internal enum class NotificationChannel(val wireValue: String) {
    GENERAL("general"), SOCIAL("social");

    fun contains(notice: UserNotification): Boolean =
        (notice.type in socialTypes) == (this == SOCIAL)

    fun attentionCount(notices: List<UserNotification>): Int=notices.distinctBy {it.id}.count {
        !it.isDismissed && contains(it) && (!it.isRead || (this==SOCIAL && it.status=="pending"))
    }
    fun hasAttention(notices: List<UserNotification>): Boolean=attentionCount(notices)>0

    companion object {
        private val socialTypes = setOf("friend_request", "friend_accepted", "group_invite", "group_accepted")
    }
}
