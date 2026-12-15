package com.example.myexpenseapp.data.entity

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class MoneyAmountTest {
    @Test fun everySupportedCurrencyProducesCentsAcceptedByTheLedger() {
        val fixture=checkNotNull(javaClass.getResource("/currency-money-cases.json")).readText()
        Json.parseToJsonElement(fixture).jsonArray.forEach {entry->
            val row=entry.jsonObject
            val code=row.getValue("code").jsonPrimitive.content
            val raw=row.getValue("entered").jsonPrimitive.double/row.getValue("rate").jsonPrimitive.double
            val stored=positiveStoredMoneyAmount(raw)
            assertEquals(code,row.getValue("stored").jsonPrimitive.double,stored,0.00000001)
            // Mirrors the database's precision constraint, independently of BigDecimal.
            assertEquals(code,Math.round(stored*100.0)/100.0,stored,0.000001)
        }
    }

    @Test fun halfCentsRoundUpAndUnrepresentableDepositsExplainTheMinimum() {
        assertEquals(1.01,storedMoneyAmount(1.005),0.0)
        assertEquals(-1.01,storedMoneyAmount(-1.005),0.0)
        assertEquals(0.01,positiveStoredMoneyAmount(0.005),0.0)
        assertEquals(0.0,storedMoneyAmount(0.0),0.0)
        val failure=assertThrows(IllegalArgumentException::class.java) {positiveStoredMoneyAmount(0.0049)}
        assertEquals(MINIMUM_BASE_AMOUNT_MESSAGE,failure.message)
        assertEquals("换算后的金额至少需要 MYR 0.01。",localizedSystemMessage(failure.message!!,"zh"))
        listOf(Double.NaN,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY).forEach {value->
            assertThrows(IllegalArgumentException::class.java) {storedMoneyAmount(value)}
        }
        listOf(0.0,-0.01,Double.NaN,Double.POSITIVE_INFINITY).forEach {value->
            assertThrows(IllegalArgumentException::class.java) {positiveStoredMoneyAmount(value)}
        }
    }

    @Test fun normalizingAnEditedRecordPreservesItsIdentityAndReceiptMetadata() {
        val original=Transaction(id=91,walletId=2,categoryId=3,userId=4,amount=10.0/0.24295,
            type=TransactionType.INCOME,note="Foreign receipt",date=1795406400000,
            receiptImageUri="fixture://receipt",groupExpenseId=5,recurringBillId=6,
            splitBill=Json.parseToJsonElement("""{"currency":"USD"}""").jsonObject)
        val stored=original.withStoredAmount()
        assertEquals(original.copy(amount=41.16),stored)
        assertEquals(10.0/0.24295,original.amount,0.0)
        assertEquals(stored,stored.withStoredAmount())
    }
}
