package com.example.myexpenseapp.data.entity

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test

class NotificationCopyTest {
    private fun budget(period:String)=UserNotification(1,1,"BUDGET_REACHED",financeDetail=buildJsonObject {put("periodType",period)})
    @Test fun dailyAndMonthlyHaveDistinctCorrectLabelsInBothLanguages() {
        assertEquals("Daily budget reached",notificationCopy(budget("DAILY"),"en").title)
        assertEquals("Monthly budget reached",notificationCopy(budget("MONTHLY"),"en").title)
        assertEquals("已达每日预算",notificationCopy(budget("DAILY"),"zh").title)
        assertEquals("已达每月预算",notificationCopy(budget("MONTHLY"),"zh").title)
    }
    @Test fun storedEnglishFinanceNoticesSwitchToChineseAndBack() {
        listOf(budget("DAILY"),budget("MONTHLY"),
            UserNotification(2,1,"SAVINGS_GOAL_REACHED",message="You've reached your \"Trip\" savings goal."),
            UserNotification(3,1,"BILL_REMINDER",title="Electricity",message="Your bill reminder is due.")
        ).forEach {notice->
            val en=notificationCopy(notice,"en");val zh=notificationCopy(notice,"zh")
            assertFalse(Regex("[\\u4e00-\\u9fff]").containsMatchIn(en.title+en.message))
            assertTrue(Regex("[\\u4e00-\\u9fff]").containsMatchIn(zh.title+zh.message))
        }
    }
    @Test fun builtInCategoriesTranslateFromEitherStoredLanguageAndCustomNamesStayIntact() {
        assertEquals("Food & Dining",localizedCategoryName("餐饮","en"))
        assertEquals("餐饮",localizedCategoryName("Food & Dining","zh"))
        assertEquals("Trip fund",localizedCategoryName("Trip fund","zh"))
        assertEquals("Chinese",languageOptionName("zh","en"))
        assertEquals("中文",languageOptionName("zh","zh"))
    }
    @Test fun legacyDuplicateFinanceRowsCollapseButSocialAndKeyedEventsRemainDistinct() {
        val base=UserNotification(1,1,"BUDGET_REACHED",title="Budget reached",message="Monthly",createdAt=1000,isRead=true)
        val rows=coalesceFinanceNotifications(listOf(base,base.copy(id=2,createdAt=1100,isRead=false)))
        assertEquals(1,rows.size);assertEquals(2L,rows[0].id);assertFalse(rows[0].isRead)
        assertEquals(2,coalesceFinanceNotifications(listOf(base.copy(type="friend_request"),base.copy(id=2,type="friend_request"))).size)
        assertEquals(2,coalesceFinanceNotifications(listOf(base.copy(eventKey="a"),base.copy(id=2,eventKey="b"))).size)
    }
    @Test fun adoptedLegacyEventsKeepTheirDistinctTypesAndDeleteOnlyRedundantCopies() {
        val base=UserNotification(1,1,"BUDGET_REACHED",title="Budget reached",message="Monthly",createdAt=1000)
        val daily=base.copy(id=2,eventKey="daily",financeDetail=buildJsonObject {put("legacy",true);put("periodType","DAILY")})
        val monthly=base.copy(id=3,eventKey="monthly",financeDetail=buildJsonObject {put("legacy",true);put("periodType","MONTHLY")})
        val rows=listOf(base,daily,monthly)
        assertEquals(2,coalesceFinanceNotifications(rows).size)
        assertEquals(listOf(1L,2L),financeNotificationDeleteIds(rows,2))
    }
    @Test fun validationMessagesFollowTheSelectedLanguage() {
        val message="Assign all item quantities before confirming."
        val zh=localizedSystemMessage(message,"zh")
        assertTrue(Regex("[\\u4e00-\\u9fff]").containsMatchIn(zh))
        assertEquals(message,localizedSystemMessage(zh,"en"))
    }
    @Test fun invitationTranslationPreservesTheActorAndGroupNames() {
        val copy=notificationCopy(UserNotification(1,1,"group_invite",message="Alice invited you to Holiday."),"zh","Alice")
        assertTrue(copy.message.contains("Alice"));assertTrue(copy.message.contains("Holiday"))
    }

    @Test fun reminderTypesAreHeadingsAndCustomNamesStayInTheBody() {
        val notice=UserNotification(3,1,"BILL_REMINDER",title="gg",financeDetail=buildJsonObject {put("billName","gg")})
        listOf(CycleType.DAILY to "Daily reminder",CycleType.WEEKLY to "Weekly reminder",
            CycleType.MONTHLY to "Monthly reminder").forEach { (cycle,heading)->
            val copy=notificationCopy(notice,"en",reminderCycle=cycle)
            assertEquals(heading,copy.title)
            assertEquals("gg\nYour bill reminder is due.",copy.message)
        }
        assertEquals("Bill reminder",notificationCopy(notice,"en").title)
        val chinese=notificationCopy(notice,"zh",reminderCycle=CycleType.WEEKLY)
        assertEquals("每周提醒",chinese.title)
        assertTrue(chinese.message.startsWith("gg\n"))
    }
}
