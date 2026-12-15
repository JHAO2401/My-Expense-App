@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myexpenseapp.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr
import java.util.Calendar
import java.util.TimeZone

/** Manage the current date and time picker requests. */
internal class MooOnPickers {
    /** Store a request to choose a date. */
    internal data class DateRequest(val year: Int,val month: Int,val day: Int,val selected: (Int,Int,Int)->Unit)
    /** Store a request to choose a time. */
    internal data class TimeRequest(val hour: Int,val minute: Int,val selected: (Int,Int)->Unit)
    internal var dateRequest by mutableStateOf<DateRequest?>(null)
    internal var timeRequest by mutableStateOf<TimeRequest?>(null)
    /** Open the date picker with this request. */
    fun date(year: Int,month: Int,day: Int,onSelected: (Int,Int,Int)->Unit) {
        timeRequest=null;dateRequest=DateRequest(year,month,day,onSelected)
    }
    /** Open the time picker with this request. */
    fun time(hour: Int,minute: Int,onSelected: (Int,Int)->Unit) {
        dateRequest=null;timeRequest=TimeRequest(hour,minute,onSelected)
    }
}

/** Keep the date and time picker state. */
@Composable
internal fun rememberMooOnPickers(): MooOnPickers {
    val pickers=remember {MooOnPickers()}
    pickers.dateRequest?.let {request->key(request) {
        MooOnDatePickerDialog(request.year,request.month,request.day,onDismiss={pickers.dateRequest=null},
            onSelected={year,month,day->pickers.dateRequest=null;request.selected(year,month,day)})
    }}
    pickers.timeRequest?.let {request->key(request) {
        MooOnTimePickerDialog(request.hour,request.minute,onDismiss={pickers.timeRequest=null},
            onSelected={hour,minute->pickers.timeRequest=null;request.selected(hour,minute)})
    }}
    return pickers
}

/** Show the app's date picker. */
@Composable
internal fun MooOnDatePickerDialog(year: Int,month: Int,day: Int,onDismiss: ()->Unit,onSelected: (Int,Int,Int)->Unit)=MooOnPickerLanguage {
    val utc=remember(year,month,day) {Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear();set(year,month,day,0,0,0)
    }.timeInMillis}
    val compact=LocalConfiguration.current.screenWidthDp<360 || LocalDensity.current.fontScale>1.3f
    val state=rememberDatePickerState(initialSelectedDateMillis=utc,
        initialDisplayMode=if(compact)DisplayMode.Input else DisplayMode.Picker)
    AppDialog(onDismiss) {MooOnPickerLanguage {
        MooOnDialogFrame(title={Text(tr("Choose date","选择日期"))},onClose=onDismiss,art=MooOnDialogArt.BILL,
            bodyPadding=8.dp,actions={MooOnDialogActions(primary={
                Button(onClick={
                    val selected=Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {timeInMillis=checkNotNull(state.selectedDateMillis)}
                    onSelected(selected.get(Calendar.YEAR),selected.get(Calendar.MONTH),selected.get(Calendar.DAY_OF_MONTH))
                },enabled=state.selectedDateMillis!=null,modifier=Modifier.testTag("dialog-date-confirm")) {Text(tr("Save","保存"))}
            },secondary={OutlinedButton(onClick=onDismiss) {Text(tr("Cancel","取消"))}})}) {
            DatePicker(state,title=null,headline=null,showModeToggle=true,
                colors=DatePickerDefaults.colors(containerColor=Color.Transparent),modifier=Modifier.fillMaxWidth())
        }
    }}
}

/** Show the app's time picker. */
@Composable
internal fun MooOnTimePickerDialog(hour: Int,minute: Int,onDismiss: ()->Unit,onSelected: (Int,Int)->Unit)=MooOnPickerLanguage {
    val state=rememberTimePickerState(initialHour=hour,initialMinute=minute,is24Hour=false)
    AppDialog(onDismiss) {MooOnPickerLanguage {
        MooOnDialogFrame(title={Text(tr("Choose time","选择时间"))},onClose=onDismiss,art=MooOnDialogArt.BILL,
            actions={MooOnDialogActions(primary={
                Button(onClick={onSelected(state.hour,state.minute)},modifier=Modifier.testTag("dialog-time-confirm")) {Text(tr("Save","保存"))}
            },secondary={OutlinedButton(onClick=onDismiss) {Text(tr("Cancel","取消"))}})}) {
            Box(Modifier.fillMaxWidth().testTag("dialog-time-input"),contentAlignment=androidx.compose.ui.Alignment.Center) {TimeInput(state)}
        }
    }}
}
