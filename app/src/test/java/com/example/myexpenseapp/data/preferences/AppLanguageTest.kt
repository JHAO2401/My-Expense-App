package com.example.myexpenseapp.data.preferences

import com.example.myexpenseapp.data.entity.localizedCategoryName
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.util.Locale
import java.util.TimeZone

class AppLanguageTest {
    private val timestamp=Instant.parse("2026-11-26T09:00:00Z").toEpochMilli()

    @Test fun timestampsFollowAppSelectionEvenWhenSystemLocaleDisagrees() {
        val originalLocale=Locale.getDefault()
        val originalZone=TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
            assertEquals("26 Nov, 9:00 AM",formatAppTimestamp(timestamp,"d MMM, h:mm a","en"))
            assertEquals("Thu, 26 Nov",formatAppTimestamp(timestamp,"EEE, d MMM","en"))
            Locale.setDefault(Locale.ENGLISH)
            assertEquals("11月26日 上午9:00",formatAppTimestamp(timestamp,"d MMM, h:mm a","zh"))
            assertEquals("11月26日 周四",formatAppTimestamp(timestamp,"EEE, d MMM","zh"))
        } finally {Locale.setDefault(originalLocale);TimeZone.setDefault(originalZone)}
    }

    @Test fun everyDisplayPatternUsesOneLanguageAndUnknownLanguageFallsBackToEnglish() {
        val patterns=listOf("h:mm a","d MMM","EEE, d MMM","d MMM, h:mm a","dd MMM yyyy",
            "dd MMM · h:mm a","EEEE, dd MMM")
        val han=Regex("[\\p{IsHan}]")
        patterns.forEach {pattern->
            assertFalse(pattern,han.containsMatchIn(formatAppTimestamp(timestamp,pattern,"en")))
            assertTrue(pattern,han.containsMatchIn(formatAppTimestamp(timestamp,pattern,"zh")))
            assertEquals(formatAppTimestamp(timestamp,pattern,"en"),formatAppTimestamp(timestamp,pattern,"unknown"))
        }
        assertEquals(Locale.ENGLISH,languageLocale("unknown"))
    }

    @Test fun allCurrencyNamesSwitchWithoutTranslatingIdentifiersOrUnknownNames() {
        val names=mapOf("MYR" to "马来西亚令吉","USD" to "美元","SGD" to "新加坡元","EUR" to "欧元",
            "GBP" to "英镑","JPY" to "日元","CNY" to "人民币","IDR" to "印度尼西亚盾","AUD" to "澳元","THB" to "泰铢")
        names.forEach {(code,chinese)->
            assertEquals(chinese,currencyDisplayName(code,"English name","zh"))
            assertEquals("English name",currencyDisplayName(code,"English name","en"))
        }
        assertEquals("Custom currency",currencyDisplayName("CUSTOM","Custom currency","zh"))
    }

    @Test fun builtInCategoryNamesSwitchBothWaysAndCustomNamesStayIntact() {
        val names=listOf("Bills" to "账单","Food & Dining" to "餐饮","Lifestyle" to "生活","Shopping" to "购物",
            "Transport" to "交通","Allowance" to "零用钱","Other Income" to "其他收入","Salary" to "薪水","Other" to "其他")
        names.forEach {(english,chinese)->
            assertEquals(english,localizedCategoryName(chinese,"en"))
            assertEquals(chinese,localizedCategoryName(english,"zh"))
        }
        listOf("旅行 food","云账本","Custom lunch").forEach {name->
            assertEquals(name,localizedCategoryName(name,"en"))
            assertEquals(name,localizedCategoryName(name,"zh"))
        }
    }
}
