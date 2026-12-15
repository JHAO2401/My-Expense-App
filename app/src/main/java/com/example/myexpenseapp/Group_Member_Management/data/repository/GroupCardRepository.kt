package com.example.myexpenseapp.data.repository

import android.content.Context
import com.example.myexpenseapp.data.entity.GroupCardState
import com.example.myexpenseapp.data.entity.MemberGroupCard
import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Define operations for group card settings. */
internal interface GroupCardService {
    /** Load the group's card settings. */
    suspend fun get(groupId: Long): GroupCardState
    /** Save changes to the selected group card. */
    suspend fun save(groupId: Long, name: String, color: String, budgetCents: Long,
        revision: Long, requestId: String): GroupCardState
    /** Update the group's card name and budget. */
    suspend fun configure(groupId: Long,memberId: Long?,card: MemberGroupCard,requestId: String): GroupCardState {
        require(memberId!=null) {"Group card appearance is unavailable."}
        return save(groupId,card.name,card.color,card.budgetCents,card.revision,requestId)
    }
    /** Update the card's privacy settings. */
    suspend fun privacy(groupId: Long,memberId: Long?,hideMoney: Boolean,hideInformation: Boolean,revision: Long,requestId: String): GroupCardState {
        error("Group card privacy is unavailable.")
    }
    /** Hide the selected group card records. */
    suspend fun hide(groupId: Long,memberId: Long?,kind: String,recordId: String): GroupCardState {
        error("Group card record removal is unavailable.")
    }
}
internal class GroupCardRepository(private val context: Context? = null) : GroupCardService {
    private val client get() = SupabaseClientProvider.client
    /** Load the group's card settings. */
    override suspend fun get(groupId: Long): GroupCardState =
        client.postgrest.rpc("group_cards_get", buildJsonObject {put("p_group_id",groupId)}).decodeAs<GroupCardState>()
    /** Update the group's card name and budget. */
    override suspend fun configure(groupId: Long,memberId: Long?,card: MemberGroupCard,requestId: String): GroupCardState {
        val mediaPath=card.pendingMediaPath?.let {
            GroupCardMediaRepository.upload(checkNotNull(context),groupId,memberId,it,checkNotNull(card.mediaMimeType),requestId)
        } ?: card.mediaPath
        return client.postgrest.rpc("group_cards_configure",buildJsonObject {
            put("p_group_id",groupId);put("p_member_id",memberId?.let(::JsonPrimitive) ?: JsonNull)
            put("p_name",card.name);put("p_color",card.color)
            put("p_budget_cents",if(memberId==null)JsonNull else JsonPrimitive(card.budgetCents))
            put("p_media_path",mediaPath?.let(::JsonPrimitive) ?: JsonNull)
            put("p_media_mime",card.mediaMimeType?.let(::JsonPrimitive) ?: JsonNull)
            put("p_revision",card.revision);put("p_request",requestId)
        }).decodeAs<GroupCardState>()
    }
    /** Update the card's privacy settings. */
    override suspend fun privacy(groupId: Long,memberId: Long?,hideMoney: Boolean,hideInformation: Boolean,revision: Long,requestId: String): GroupCardState {
        require(memberId!=null) {"Privacy settings apply only to your own member card."}
        return client.postgrest.rpc("group_cards_set_privacy",buildJsonObject {
            put("p_group_id",groupId);put("p_member_id",memberId)
            put("p_hide_money",hideMoney);put("p_hide_information",hideInformation)
            put("p_revision",revision);put("p_request",requestId)
        }).decodeAs<GroupCardState>()
    }
    /** Hide the selected group card records. */
    override suspend fun hide(groupId: Long,memberId: Long?,kind: String,recordId: String): GroupCardState =
        client.postgrest.rpc("group_cards_hide_record",buildJsonObject {
            put("p_group_id",groupId);put("p_member_id",memberId?.let(::JsonPrimitive) ?: JsonNull)
            put("p_kind",kind);put("p_record_id",recordId)
        }).decodeAs<GroupCardState>()

    /** Save changes to the selected group card. */
    override suspend fun save(groupId: Long, name: String, color: String, budgetCents: Long,
        revision: Long, requestId: String): GroupCardState =
        client.postgrest.rpc("group_cards_save",buildJsonObject {
            put("p_group_id",groupId);put("p_name",name);put("p_color",color);put("p_budget_cents",budgetCents)
            put("p_revision",revision);put("p_request",requestId)
        }).decodeAs<GroupCardState>()
}
