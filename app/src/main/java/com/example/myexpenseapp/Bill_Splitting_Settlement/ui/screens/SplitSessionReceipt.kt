package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.entity.SavedReceipt
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Create an editable receipt from a split session. */
internal fun SavedReceipt.splitDraft(): ReceiptDraft {
    val dateTime=Instant.ofEpochMilli(purchaseDate).atZone(ZoneId.systemDefault())
    return ReceiptDraft(merchant=merchant,
        date=if(dateKnown) dateTime.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) else "",
        time=if(timeKnown) dateTime.format(DateTimeFormatter.ofPattern("h:mm a",Locale.US)) else "",
        total=total,subtotal=subtotal.orEmpty(),tax=tax.orEmpty(),taxUnit=taxUnit,taxRate=taxRate,
        discount=discount.orEmpty(),discountUnit=discountUnit,currency=currency,category=category,
        codes=codes,items=items,charges=charges,sourceUrl=sourceUrl,rawText=rawText)
}
