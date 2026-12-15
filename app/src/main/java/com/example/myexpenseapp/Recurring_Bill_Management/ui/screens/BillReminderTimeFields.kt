package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.BillSchedule
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.preferences.AppSettings
import kotlinx.coroutines.delay

/** Check that the selected reminder time is valid. */
internal fun reminderTimeError(dueDate: Long,now: Long=System.currentTimeMillis()): String? =
    try {BillSchedule.requireFutureReminder(dueDate,now);null}
    catch(_:IllegalArgumentException) {tr(BillSchedule.PAST_REMINDER_MESSAGE,"提醒时间已过去，请选择未来的日期和时间。")}

/** Choose the time for the bill reminder. */
@Composable
internal fun BillReminderTimeFields(dueDate: Long,onDate: ()->Unit,onTime: ()->Unit,enabled: Boolean=true) {
    var referenceTime by remember(dueDate) {mutableLongStateOf(System.currentTimeMillis())}
    LaunchedEffect(dueDate) {
        referenceTime=System.currentTimeMillis()
        if(dueDate>referenceTime) {
            delay(dueDate-referenceTime+1)
            referenceTime=System.currentTimeMillis()
        }
    }
    val error=reminderTimeError(dueDate,referenceTime)
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            ReminderTimeCell(tr("Date","日期"),AppSettings.formatDateTime(dueDate,"EEE, d MMM"),
                Icons.Outlined.CalendarMonth,onDate,enabled,error!=null,Modifier.weight(1f).fillMaxHeight(),"bill-reminder-date")
            ReminderTimeCell(tr("Time","时间"),AppSettings.formatDateTime(dueDate,"h:mm a"),
                Icons.Outlined.AccessTime,onTime,enabled,error!=null,Modifier.weight(1f).fillMaxHeight(),"bill-reminder-time")
        }
        error?.let {
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.Top) {
                ExpenseIcon(ExpenseIcon.Info,Modifier.padding(top=2.dp).size(16.dp),MaterialTheme.colorScheme.error)
                Text(it,Modifier.weight(1f).testTag("bill-reminder-time-error"),
                    style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ReminderTimeCell(label: String,value: String,icon: ImageVector,onClick: ()->Unit,
    enabled: Boolean,error: Boolean,modifier: Modifier,tag: String) {
    val colours=MaterialTheme.colorScheme
    Surface(onClick=onClick,enabled=enabled,modifier=modifier.heightIn(min=68.dp).testTag(tag),shape=RoundedCornerShape(14.dp),
        color=colours.surfaceVariant,contentColor=colours.onSurface,
        border=BorderStroke(1.dp,if(error)colours.error else colours.outlineVariant)) {
        Column(Modifier.padding(horizontal=12.dp,vertical=11.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                Icon(icon,null,Modifier.size(16.dp),tint=if(error)colours.error else colours.primary)
                Text(label,Modifier.weight(1f),style=MaterialTheme.typography.labelSmall,color=colours.onSurfaceVariant,maxLines=1)
                Icon(Icons.Outlined.ChevronRight,null,Modifier.size(12.dp),tint=colours.onSurfaceVariant)
            }
            BasicText(value,Modifier.fillMaxWidth().testTag(tag+"-value"),maxLines=1,softWrap=false,
                autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=13.sp),
                style=MaterialTheme.typography.labelLarge.copy(color=colours.onSurface,fontWeight=FontWeight.Bold))
        }
    }
}
