package com.example.myexpenseapp.data.entity

/** Collapse only identical legacy finance notices; social messages and keyed events stay distinct. */
fun UserNotification.legacyFinanceNoticeKey():String? =
    if(eventKey==null && financeDetail==null && type in setOf("BUDGET_REACHED","SAVINGS_GOAL_REACHED"))
        listOf(type,title,message,(createdAt/60_000).toString()).joinToString("\u001f")
    else null

/** Check whether the notice came from an older format. */
fun UserNotification.isAdoptedFinanceNotice():Boolean = financeDetail?.get("legacy")?.toString()=="true"

/** Merge notices that represent the same event. */
fun coalesceFinanceNotifications(rows:List<UserNotification>):List<UserNotification> {
    val adopted=rows.filter {it.isAdoptedFinanceNotice()}.mapNotNull {
        it.copy(eventKey=null,financeDetail=null).legacyFinanceNoticeKey()
    }.toSet()
    return rows.filterNot {it.legacyFinanceNoticeKey() in adopted}.groupBy {
        it.legacyFinanceNoticeKey() ?: "id:${it.id}"
    }.values.map {group->group.maxBy {it.id}.copy(isRead=group.all {it.isRead})}.sortedByDescending {it.id}
}
/** Find all notice rows for the selected event. */
fun financeNotificationDeleteIds(rows:List<UserNotification>,id:Long):List<Long> {
    val original=rows.firstOrNull {it.id==id} ?: return listOf(id)
    val key=if(original.isAdoptedFinanceNotice())original.copy(eventKey=null,financeDetail=null).legacyFinanceNoticeKey()
        else original.legacyFinanceNoticeKey()
    return rows.filter {it.id==id || key!=null && it.legacyFinanceNoticeKey()==key}.map {it.id}
}
