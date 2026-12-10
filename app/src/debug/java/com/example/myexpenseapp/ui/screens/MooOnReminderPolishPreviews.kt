package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.CycleType
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.*
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Preview(name="Solid reminder controls",widthDp=1080,heightDp=800)
@Composable
private fun MooOnReminderPolishPreview() {
    Row(Modifier.fillMaxSize()) {
        listOf(AppearanceStyle.CREAM,AppearanceStyle.ICE,AppearanceStyle.COCOA).forEach {style->
            MyExpenseAppTheme(appearance=style) {
                Column(Modifier.weight(1f).fillMaxHeight().mooOnBackground()) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        MooOnDialogFrame(title={Text("Bill reminder")},onClose={},art=MooOnDialogArt.BILL,
                            actions={MooOnDialogActions(primary={
                                Button(onClick={},contentPadding=PaddingValues(horizontal=10.dp,vertical=10.dp)) {MooOnActionLabel("Save reminder")}
                            },secondary={OutlinedButton(onClick={}) {MooOnActionLabel("Cancel")}})}) {
                            OutlinedButton(onClick={},modifier=Modifier.fillMaxWidth()) {Text("Choose icon")}
                            OutlinedTextField("gg",{},label={Text("Bill name")},modifier=Modifier.fillMaxWidth())
                            OutlinedTextField("10.00",{},label={Text("Amount (RM)")},modifier=Modifier.fillMaxWidth())
                            Text("Repeat")
                            BillReminderFrequencySelector(CycleType.WEEKLY) {}
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(16.dp)) {
                        NotificationCardContent(UserNotification(-9903,-9901,"BILL_REMINDER",title="gg",
                            financeDetail=buildJsonObject {put("billName","gg")}),reminderCycle=CycleType.WEEKLY)
                    }
                }
            }
        }
    }
}
