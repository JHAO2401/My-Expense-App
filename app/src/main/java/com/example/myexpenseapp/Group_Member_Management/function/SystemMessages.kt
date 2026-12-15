package com.example.myexpenseapp.data.entity

private val systemMessages=mapOf(
    MINIMUM_BASE_AMOUNT_MESSAGE to "换算后的金额至少需要 MYR 0.01。",
    "Enter a valid positive amount." to "请输入有效的正数金额。",
    "Enter a valid amount." to "请输入有效金额。",
    BillSchedule.PAST_REMINDER_MESSAGE to "提醒时间已过去，请选择未来的日期和时间。",
    "Enter a receipt description." to "请输入收据说明。",
    "Select a date and time before splitting." to "分账前请选择日期和时间。",
    "Select a date before splitting." to "分账前请选择日期。",
    "Select a time before splitting." to "分账前请选择时间。",
    "Enter a valid positive receipt total." to "请输入有效的收据总额。",
    "Add the receipt items before splitting." to "请先添加收据商品，再进行分账。",
    "Split receipts can contain up to 200 items." to "每张分账收据最多包含 200 项商品。",
    "Add at least one other person." to "请至少添加一位其他参与者。",
    "Check the people on this bill." to "请检查这张账单的参与者。",
    "Guests belong in Custom bills. Choose group members for a group bill." to "访客请使用自定义分账；群组账单请选择群组成员。",
    "Choose a different animal avatar for each guest." to "请为每位访客选择不同的动物头像。",
    "Check the item names, quantities and amounts." to "请检查商品名称、数量和金额。",
    "Check the item assignments." to "请检查商品分配。",
    "Assign all item quantities before confirming." to "请先分配全部商品数量，再确认。",
    "Refresh the exchange rate before saving." to "请先刷新汇率，再保存。",
    "This bill exceeds the supported amount." to "这张账单的金额超出支持范围。",
    "Complete the receipt item names, quantities and amounts." to "请补全商品名称、数量和金额。",
    "Enter a valid item subtotal." to "请输入有效的商品小计。",
    "Items and subtotal don’t match." to "商品金额与小计不一致。",
    "Check the tax, fees and discount values." to "请检查税额、费用和折扣。",
    "Total paid doesn’t match." to "实付金额不一致。"
)
/** Show a system message in the selected language. */
fun localizedSystemMessage(message:String,language:String):String =
    if(language=="zh")systemMessages[message] ?: message
    else systemMessages.entries.firstOrNull {it.value==message}?.key ?: message
