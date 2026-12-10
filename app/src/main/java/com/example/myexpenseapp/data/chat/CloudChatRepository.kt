package com.example.myexpenseapp.data.chat

import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** RPCs append/delete under a server row lock; clients never replace the JSON chat column. */
internal class CloudChatRepository {
    private suspend fun <T> call(action: suspend () -> T): T = try { action() }
    catch (cancelled: CancellationException) { throw cancelled }
    catch (failure: Exception) {
        val detail = failure.message.orEmpty()
        if (detail.contains("PGRST202") || detail.contains("schema cache", true) || detail.contains("does not exist", true))
            throw IllegalStateException(tr("Chat needs the expense_db.sql server update.", "聊天需要先执行 expense_db.sql 服务器更新。"), failure)
        throw failure
    }
    private fun JsonObjectBuilder.thread(key: Long) {
        require(key != 0L && key != Long.MIN_VALUE)
        put("thread_type", if (key < 0) "group" else "friend"); put("target_id", kotlin.math.abs(key))
    }
    suspend fun read(key: Long, after: Long): ChatPage = call {
        SupabaseClientProvider.client.postgrest.rpc("social_chat_read", buildJsonObject {
            thread(key); put("after_revision", after)
        }).decodeAs<ChatPage>()
    }
    suspend fun send(key: Long, id: String, text: String): ChatWireEvent = call {
        SupabaseClientProvider.client.postgrest.rpc("social_chat_send", buildJsonObject {
            thread(key); put("message_id", id); put("message_text", text.trim())
        }).decodeAs<ChatWireEvent>()
    }
    suspend fun delete(key: Long, id: String): ChatWireEvent = call {
        SupabaseClientProvider.client.postgrest.rpc("social_chat_delete", buildJsonObject {
            thread(key); put("message_id", id)
        }).decodeAs<ChatWireEvent>()
    }
}
