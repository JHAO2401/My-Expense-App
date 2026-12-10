package com.example.myexpenseapp.data.entity

import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonPrimitive

data class NotificationCopy(val title:String,val message:String)

/** System copy follows the viewer's language; names and other user content stay as entered. */
fun notificationCopy(notice:UserNotification,language:String,actorName:String?=null,reminderCycle:CycleType?=null):NotificationCopy {
    fun word(en:String,zh:String)=if(language=="zh")zh else en
    fun detail(key:String)=(notice.financeDetail?.get(key) as? JsonPrimitive)?.contentOrNull
    return when(notice.type) {
        "DEBT_NOTICE" -> {
            val person=detail("personName") ?: actorName ?: word("Your friend","对方")
            val cents=detail("amountCents")?.toLongOrNull() ?: 0L
            val amount=com.example.myexpenseapp.data.preferences.AppSettings.formatAmount(cents/100.0)
            when(detail("kind")){
                "LEND"->NotificationCopy(word("Loan received","收到借款"),
                    word("$person lent you $amount. View Owed in Records.","$person 借给你 $amount，可在记录的 Owed 查看。"))
                "BORROW"->NotificationCopy(word("Loan recorded","借款已记录"),
                    word("$person recorded owing you $amount.","$person 已记录欠你 $amount。"))
                "REPAY"->NotificationCopy(word("Repayment received","收到还款"),
                    word("$person repaid $amount.","$person 已归还 $amount。"))
                else->NotificationCopy(word("Repayment recorded","还款已记录"),
                    word("$person recorded your repayment of $amount.","$person 已记录你归还的 $amount。"))
            }
        }
        "WALLET_TRANSFER" -> {
            val from=detail("fromWalletName") ?: word("Source wallet","转出钱包")
            val to=detail("toWalletName") ?: word("Destination wallet","转入钱包")
            val cents=detail("amountCents")?.toLongOrNull() ?: 0L
            val amount=com.example.myexpenseapp.data.preferences.AppSettings.formatAmount(cents/100.0)
            NotificationCopy(word("Wallet transfer","钱包转账"),from+" → "+to+"\n"+amount)
        }
        "BUDGET_REACHED" -> {
            val daily=detail("periodType")=="DAILY" ||
                (detail("periodType")==null && (notice.message.contains("daily",true) || notice.message.contains("每日")))
            val category=detail("categoryName")?.takeIf {it.isNotBlank()}?.let {localizedCategoryName(it,language)}
            val period=if(daily)word("daily","每日") else word("monthly","每月")
            NotificationCopy(word(if(daily)"Daily budget reached" else "Monthly budget reached",if(daily)"已达每日预算" else "已达每月预算"),
                if(category==null)word("You've reached your $period budget.","已达到$period"+"预算。")
                else word("You've reached your $period budget for $category.","「$category」已达到$period"+"预算。"))
        }
        "SAVINGS_GOAL_REACHED" -> {
            val name=detail("goalName") ?: Regex("\\\"([^\\\"]+)\\\"").find(notice.message)?.groupValues?.get(1)
            NotificationCopy(word("Savings goal achieved 🎉","储蓄目标已达成 🎉"),
                if(name==null)word("You've reached your savings goal.","已达到储蓄目标。")
                else word("You've reached your \"$name\" savings goal.","已达到「$name」储蓄目标。"))
        }
        "BILL_REMINDER" -> {
            val cycle=reminderCycle ?: CycleType.entries.firstOrNull {it.name.equals(detail("cycleType"),true)}
            val name=detail("billName") ?: notice.title
            NotificationCopy(billReminderTitle(cycle,language),
                listOf(name.takeIf {it.isNotBlank()},word("Your bill reminder is due.","账单已到提醒时间。")).filterNotNull().joinToString("\n"))
        }
        else -> {
            val separators=listOf(" would like"," wants"," invited"," accepted"," joined")
            val person=actorName ?: notice.message.takeIf {message->separators.any {it in message}}?.let {message->
                separators.fold(message) {value,separator->value.substringBefore(separator)}
            }?.takeIf {it.isNotBlank() && it.length<80}
            val group=notice.message.substringAfter(" invited you to ","").removeSuffix(".").takeIf {it.isNotBlank()}
            val bill=notice.message.substringAfter(" invited you to join ","").substringBefore(". Open").removeSuffix(".")
                .takeIf {it.isNotBlank() && it!="a split bill"}
            when(notice.type) {
                "friend_request" -> NotificationCopy(word("Friend request","好友申请"),
                    word("${person ?: "Someone"} wants to add you as a friend.","${person ?: "有人"}希望添加你为好友。"))
                "friend_accepted" -> NotificationCopy(word("Friend request accepted","好友申请已接受"),
                    word("${person ?: "Your friend"} accepted your friend request.","${person ?: "对方"}已接受你的好友申请。"))
                "group_invite" -> NotificationCopy(word("Group invitation","群组邀请"),
                    if(group==null)word("${person ?: "Someone"} invited you to a group.","${person ?: "有人"}邀请你加入群组。")
                    else word("${person ?: "Someone"} invited you to $group.","${person ?: "有人"}邀请你加入「$group」。"))
                "group_accepted" -> NotificationCopy(word("Group invitation accepted","群组邀请已接受"),
                    word("${person ?: "Your friend"} accepted the group invitation.","${person ?: "对方"}已接受群组邀请。"))
                "bill_invite" -> NotificationCopy(word("Split bill invitation","分账邀请"),
                    if(bill==null)word("${person ?: "Someone"} invited you to split a bill.","${person ?: "有人"}邀请你参与分账。")
                    else word("${person ?: "Someone"} invited you to split $bill.","${person ?: "有人"}邀请你参与「$bill」分账。"))
                "bill_ready" -> NotificationCopy(word("Split bill ready","分账已保存"),word("Your split bill is ready to view.","你的分账已保存，可以查看账单。"))
                "bill_reminder" -> NotificationCopy(word("Split bill reminder","分账提醒"),word("${person ?: "The host"} asked you to join the split.","${person ?: "发起人"}提醒你进入分账。"))
                else -> NotificationCopy(notice.title,notice.message)
            }
        }
    }
}

/** The reminder's kind is the heading; the user's bill name belongs in the content. */
fun billReminderTitle(cycle: CycleType?,language: String): String = if(language=="zh")when(cycle) {
    CycleType.DAILY->"每日提醒";CycleType.WEEKLY->"每周提醒";CycleType.MONTHLY->"每月提醒";null->"账单提醒"
} else when(cycle) {
    CycleType.DAILY->"Daily reminder";CycleType.WEEKLY->"Weekly reminder";CycleType.MONTHLY->"Monthly reminder";null->"Bill reminder"
}
