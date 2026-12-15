package com.example.myexpenseapp.data.entity

/** Explain that an active group split must finish. */
internal fun groupSplitRemovalMessage() = com.example.myexpenseapp.data.preferences.AppSettings.tr(
    "Finish the split bill or tap End split before deleting or leaving this group.",
    "请先完成分账或点击「结束分账」，再删除或退出群组。"
)

/** Explain that the member's balance must be cleared. */
internal fun groupMemberBalanceMessage() = com.example.myexpenseapp.data.preferences.AppSettings.tr(
    "This member still has a group balance. Ask them to bring it to zero before removing them.",
    "此成员的群组余额尚未清零，请先让对方清零余额，再移除成员。"
)
