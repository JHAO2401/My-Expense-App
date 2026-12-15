package com.example.myexpenseapp.data.chat

/** Create the shared chat name for two users. */
internal fun privateChatTopic(firstId: Long, secondId: Long): String {
    require(firstId > 0 && secondId > 0 && firstId != secondId)
    return "chat:${minOf(firstId, secondId)}:${maxOf(firstId, secondId)}"
}
/** Choose the private or group chat channel. */
internal fun chatTopic(userId: Long, thread: Long): String =
    if (thread < 0) "group-chat:${-thread}" else privateChatTopic(userId, thread)
