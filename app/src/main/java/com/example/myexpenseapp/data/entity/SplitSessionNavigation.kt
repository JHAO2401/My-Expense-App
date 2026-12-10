package com.example.myexpenseapp.data.entity

import kotlinx.coroutines.flow.MutableStateFlow

internal data class SplitSessionOpenRequest(val userId: Long,val key: SplitSessionKey)
internal object SplitSessionNavigation {
    val request=MutableStateFlow<SplitSessionOpenRequest?>(null)
    fun open(userId: Long,ownerId: Long,billId: String) { request.value=SplitSessionOpenRequest(userId,SplitSessionKey(ownerId,billId)) }
}
