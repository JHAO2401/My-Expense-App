package com.example.myexpenseapp.data.repository

import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.put

/** Store a user found by a social search. */
@kotlinx.serialization.Serializable
internal data class SocialPerson(val id: Long, val name: String, val relationship: String = "none")

/** Friend requests and invitations use server-authorized RPCs. */
internal class SocialRepository {
    private val client get() = SupabaseClientProvider.client

    private suspend fun <T> socialCall(action: suspend () -> T): T = try { action() }
    catch (cancelled: CancellationException) { throw cancelled }
    catch (failure: Exception) {
        val detail = failure.message.orEmpty()
        if (detail.contains("group_split_in_progress")) throw com.example.myexpenseapp.data.entity.GroupSplitInProgress()
        if (detail.contains("PGRST202") || detail.contains("PGRST204") ||
            detail.contains("schema cache", true) || detail.contains("does not exist", true)) {
            throw IllegalStateException(tr(
                "Friend requests and invitations need the social server update.",
                "好友申请和群组邀请需要先更新服务器。"
            ), failure)
        }
        throw failure
    }

    /** Find users matching the entered name. */
    suspend fun searchPeople(name: String): List<SocialPerson> = socialCall {
        client.postgrest.rpc("social_search_people", buildJsonObject { put("search_name", name.trim()) })
            .decodeList<SocialPerson>()
    }

    /** Send a friend request to this user. */
    suspend fun requestFriend(targetUserId: Long): Long = socialCall {
        client.postgrest.rpc("social_request_friend", buildJsonObject {
            put("target_user_id", targetUserId)
        }).decodeAs<Long>()
    }

    /** Create a group and invite selected friends. */
    suspend fun createGroup(name: String, friends: Set<Long>): Long = socialCall {
        client.postgrest.rpc("social_create_group", buildJsonObject {
            put("group_name", name.trim())
            put("friend_ids", JsonArray(friends.map(::JsonPrimitive)))
        }).decodeAs<Long>()
    }

    /** Invite selected friends to the group. */
    suspend fun inviteFriends(groupId: Long, friends: Set<Long>): Int = socialCall {
        client.postgrest.rpc("social_invite_group", buildJsonObject {
            put("target_group_id", groupId)
            put("friend_ids", JsonArray(friends.map(::JsonPrimitive)))
        }).decodeAs<Int>()
    }

    /** Accept or decline a social invitation. */
    suspend fun respond(requestId: Long, accept: Boolean): String = socialCall {
        client.postgrest.rpc("social_respond_request", buildJsonObject {
            put("request_id", requestId)
            put("accept_request", accept)
        }).decodeAs<String>()
    }

    /** Check whether an active split prevents group removal. */
    suspend fun groupRemovalBlocked(groupId: Long): Boolean = socialCall {
        client.postgrest.rpc("group_removal_blocked", buildJsonObject {
            put("p_group_id", groupId)
        }).decodeAs<Boolean>()
    }

    /** Leave the group and handle owner transfer. */
    suspend fun leaveGroup(groupId: Long, successorId: Long?, deleteEmptyGroup: Boolean): String = socialCall {
        client.postgrest.rpc("social_leave_group", buildJsonObject {
            put("target_group_id", groupId)
            if (successorId != null) put("successor_user_id", successorId)
            put("delete_empty_group", deleteEmptyGroup)
        }).decodeAs<String>().also {
            check(it in setOf("left", "transferred", "deleted")) {
                tr("Could not confirm that you left the group.", "未能确认退出群组，请重试。")
            }
        }
    }

    /** Load requests sent by the current user. */
    suspend fun outgoing(userId: Long): List<UserNotification> = socialCall {
        client.from("user_notification").select {
            filter { eq("actorId", userId); eq("status", "pending") }
        }.decodeList<UserNotification>()
    }
}
