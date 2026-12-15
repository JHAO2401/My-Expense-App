package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** Store the group's name and owner. */
@Serializable
data class Group(
    val id: Long = 0,
    val name: String,
    val createdBy: Long,
    val createdAt: Long = System.currentTimeMillis()
)

/** List the states of a group removal check. */
internal enum class GroupRemovalCheck { CHECKING, READY, BLOCKED, FAILED }


/** Report a group that still has an active split. */
internal class GroupSplitInProgress : IllegalStateException(groupSplitRemovalMessage())


/** Report a member whose group balance needs clearing. */
internal class GroupMemberHasBalance : IllegalStateException(groupMemberBalanceMessage())
