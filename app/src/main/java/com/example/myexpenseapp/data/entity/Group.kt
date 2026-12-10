package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
data class Group(
    val id: Long = 0,
    val name: String,
    val createdBy: Long,
    val createdAt: Long = System.currentTimeMillis()
)

internal enum class GroupRemovalCheck { CHECKING, READY, BLOCKED, FAILED }

internal fun groupSplitRemovalMessage() = com.example.myexpenseapp.data.preferences.AppSettings.tr(
    "Finish the split bill or tap End split before deleting or leaving this group.",
    "请先完成分账或点击「结束分账」，再删除或退出群组。"
)

internal class GroupSplitInProgress : IllegalStateException(groupSplitRemovalMessage())

internal fun groupMemberBalanceMessage() = com.example.myexpenseapp.data.preferences.AppSettings.tr(
    "This member still has a group balance. Ask them to bring it to zero before removing them.",
    "此成员的群组余额尚未清零，请先让对方清零余额，再移除成员。"
)

internal class GroupMemberHasBalance : IllegalStateException(groupMemberBalanceMessage())
