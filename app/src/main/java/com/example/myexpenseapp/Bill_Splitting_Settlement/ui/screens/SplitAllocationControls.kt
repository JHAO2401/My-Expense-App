package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.OutlinedTextField

/** Get the translated name of the split mode. */
internal fun splitModeLabel(mode: SplitAllocationMode)=when(mode){
    SplitAllocationMode.DEFAULT->tr("Default","默认")
    SplitAllocationMode.EQUAL->tr("Equal","平均")
    SplitAllocationMode.PERCENTAGE->tr("Percentage","百分比")
}

/** Choose how the bill is divided. */
@Composable
internal fun SplitAllocationPicker(mode: SplitAllocationMode,enabled: Boolean,onSelect:(SplitAllocationMode)->Unit){
    var expanded by remember {mutableStateOf(false)}
    var dragged by remember {mutableFloatStateOf(0f)}
    val threshold=with(LocalDensity.current){18.dp.toPx()}
    Box{
        OutlinedButton(onClick={expanded=true},enabled=enabled,modifier=Modifier.heightIn(min=40.dp)
            .testTag("split-allocation-toggle").draggable(
                state=rememberDraggableState{dy->dragged+=dy;if(dragged>threshold){expanded=true;dragged=0f}},
                orientation=Orientation.Vertical,enabled=enabled,
                onDragStarted={dragged=0f},onDragStopped={dragged=0f})){
            BasicText(tr("Mode","方式")+": "+splitModeLabel(mode),Modifier.widthIn(max=128.dp),maxLines=1,
                autoSize=TextAutoSize.StepBased(minFontSize=9.sp,maxFontSize=13.sp),
                style=MaterialTheme.typography.labelMedium.copy(color=LocalContentColor.current))
            Icon(Icons.Outlined.ExpandMore,null,Modifier.padding(start=4.dp).size(18.dp))
        }
        DropdownMenu(expanded&&enabled,onDismissRequest={expanded=false}){
            SplitAllocationMode.entries.forEach{option->
                DropdownMenuItem(text={Text(splitModeLabel(option))},onClick={expanded=false;onSelect(option)},
                    modifier=Modifier.testTag("split-allocation-"+option.name),
                    trailingIcon={if(option==mode)Icon(Icons.Outlined.Check,null,Modifier.size(20.dp))})
            }
        }
    }
}

/** Show an item in an equally divided receipt. */
@Composable
internal fun SplitEqualReceiptItem(document: SplitBillDocument,index: Int){
    val item=document.receipt.items[index]
    Surface(shape=RoundedCornerShape(16.dp),
        color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),
        modifier=Modifier.fillMaxWidth().testTag("split-equal-item-"+index)){
        Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(item.name,fontWeight=FontWeight.Medium)
                Text(tr("Quantity: ","数量：")+item.quantity,style=MaterialTheme.typography.bodySmall)
            }
            Text(splitDisplay(splitMoneyCents(item.amount),document.receipt.currency),style=MaterialTheme.typography.labelLarge)
        }
    }
}

/** Enter one person's share percentage. */
@Composable
internal fun SplitPercentageRow(document: SplitBillDocument,person: SplitPerson,userId: Long,enabled: Boolean,
    onChange:(String,Int)->Unit){
    val value=document.percentages[person.id] ?: 0
    var draft by rememberSaveable(document.id,person.id){mutableStateOf(percentageText(value))}
    var error by remember {mutableStateOf<String?>(null)}
    LaunchedEffect(value){
        if(percentageBasisPoints(draft)!=value)draft=percentageText(value)
    }
    Column(Modifier.fillMaxWidth().testTag("split-percentage-person-"+person.id)){
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
            SplitPersonAvatar(person,size=34.dp)
            Text(if(person.userId==userId)tr("You","你")+" · "+person.name else person.name,
                Modifier.weight(1f),maxLines=2,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Medium)
            OutlinedTextField(draft,{next->
                val bps=percentageBasisPoints(next)
                when{
                    bps==null->error=tr("Use 0–100, with up to 2 decimal places.","请输入 0 至 100，最多两位小数。")
                    document.percentageTotal()-value+bps>10000->error=tr("The total cannot exceed 100%.","合计不能超过 100%。")
                    else->{draft=next;error=null;onChange(person.id,bps)}
                }
            },enabled=enabled,singleLine=true,isError=error!=null,
                label={Text(tr("Share","比例"))},suffix={Text("%")},
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),
                modifier=Modifier.width(112.dp).testTag("split-percent-"+person.id))
        }
        error?.let{Text(it,Modifier.padding(top=5.dp).testTag("split-percent-error-"+person.id),
            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)}
    }
}
