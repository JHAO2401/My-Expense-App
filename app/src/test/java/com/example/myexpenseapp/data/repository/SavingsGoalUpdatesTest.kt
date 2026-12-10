package com.example.myexpenseapp.data.repository

import com.example.myexpenseapp.data.entity.SavingsGoal
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class SavingsGoalUpdatesTest {
    @Test fun resetIncludesZeroEvenWhenTheEntitySerializerOmitsDefaults() {
        val goal = SavingsGoal(id = 1, userId = 1, name = "Goal", targetAmount = 500.0,
            currentAmount = 510.0, targetDate = 0)
        val oldRequest = Json.parseToJsonElement(Json.encodeToString(goal.copy(currentAmount = 0.0))).jsonObject
        assertFalse(oldRequest.containsKey("currentAmount"))
        val reset = Json.parseToJsonElement(Json.encodeToString(SavingsGoalProgressUpdate(0.0))).jsonObject
        assertEquals(setOf("currentAmount"), reset.keys)
        assertEquals(0.0, reset.getValue("currentAmount").jsonPrimitive.double, 0.0)
        assertEquals(510.0, goal.currentAmount, 0.0)
    }

    @Test fun settingsPersistTurningAutoSaveOffWithoutSendingStaleProgress() {
        val edit = SavingsGoalSettingsUpdate("Renamed", 500.0, 0, "savings", "#6200EE", false, 0.0)
        val request = Json.parseToJsonElement(Json.encodeToString(edit)).jsonObject
        assertFalse(request.getValue("autoSaveIncome").jsonPrimitive.boolean)
        assertEquals(0.0, request.getValue("autoSaveAmount").jsonPrimitive.double, 0.0)
        assertFalse(request.containsKey("currentAmount"))
        assertFalse(request.containsKey("id"))
        assertFalse(request.containsKey("userId"))
        assertEquals(500.0, request.getValue("targetAmount").jsonPrimitive.double, 0.0)
    }
}
