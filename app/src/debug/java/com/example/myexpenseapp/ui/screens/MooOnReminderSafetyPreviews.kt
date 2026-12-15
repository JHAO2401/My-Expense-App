package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.entity.CycleType
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.*
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Preview(name="Reminder errors and aligned notifications",widthDp=820,heightDp=820)
@Composable
private fun MooOnReminderSafetyPreview() {
    MyExpenseAppTheme(appearance=AppearanceStyle.MACARON) {
        Row(Modifier.fillMaxSize().mooOnBackground()) {
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().height(390.dp)) {
                    MooOnDialogFrame(title={Text("gg")},onClose={},art=MooOnDialogArt.SAVINGS) {
                        RecordActionButtons(listOf(
                            RecordAction("Edit",ExpenseIcon.Settings) {},
                            RecordAction("Reset savings progress",ExpenseIcon.Savings) {},
                            RecordAction("Delete",ExpenseIcon.Delete,true) {}
                        )) {}
                    }
                }
                Column(Modifier.padding(24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text("Reminder date & time")
                    BillReminderTimeFields(System.currentTimeMillis()-3_600_000,{},{})
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                MooOnDialogFrame(title={Text("Notifications")},onClose={},art=MooOnDialogArt.NOTIFICATIONS,
                    actions={MooOnDialogActions(primary={Button(onClick={}) {MooOnActionLabel("Done")}})}) {
                    listOf(
                        UserNotification(-1,1,"BILL_REMINDER",title="gg",createdAt=1795568460000L,
                            financeDetail=buildJsonObject {put("billName","gg")}),
                        UserNotification(-2,1,"BILL_REMINDER",title="gg",createdAt=1795482180000L,
                            financeDetail=buildJsonObject {put("billName","gg")}),
                        UserNotification(-3,1,"BUDGET_REACHED",createdAt=1795429620000L,
                            financeDetail=buildJsonObject {put("periodType","MONTHLY")})
                    ).forEach {NotificationCardContent(it,reminderCycle=CycleType.WEEKLY)}
                }
            }
        }
    }
}
