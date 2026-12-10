package com.example.myexpenseapp.data.entity

import kotlinx.serialization.json.*

/** The reviewed receipt and allocation, independent of payment flags or the host's selected wallet. */
internal fun SplitBillDocument.cardPaymentBasis(): JsonObject = buildJsonObject {
    put("id",id)
    put("groupId",groupId?.let(::JsonPrimitive) ?: JsonNull)
    put("exchangeRate",exchangeRate)
    put("receipt",buildJsonObject {
        put("merchant",receipt.merchant);put("currency",receipt.currency);put("total",receipt.total)
        put("pages",JsonArray(receipt.pages.map(::JsonPrimitive)))
        put("sourceUrl",receipt.sourceUrl?.let(::JsonPrimitive) ?: JsonNull)
        put("items",JsonArray(receipt.items.map { item -> buildJsonObject {
            put("name",item.name);put("quantity",item.quantity);put("amount",item.amount)
        } }))
    })
    put("people",JsonArray(people.map {JsonPrimitive(it.id)}))
    if (coveredBy.isNotEmpty()) {
        put("coveredBy", buildJsonObject { coveredBy.forEach { (borrower, payer) -> put(borrower, payer) } })
    }
    if(allocationMode!=SplitAllocationMode.DEFAULT) {
        put("allocationMode",allocationMode.name)
        put("percentages",buildJsonObject {percentages.forEach {(person,value)->put(person,value)}})
    }
    put("portions",JsonArray(portions.map { portion -> buildJsonObject {
        put("itemIndex",portion.itemIndex);put("quantity",portion.quantity)
        put("people",JsonArray(portion.people.map(::JsonPrimitive)))
    } }))
}
