package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.GroupCardChartPart
import com.example.myexpenseapp.data.entity.groupCardChartParts
import com.example.myexpenseapp.data.preferences.tr

/** Prepare the group's weekly spending chart. */
internal fun groupWeekChart(values: List<Long>): List<Pair<String,Long>> =
    listOf(tr("Mon","周一"),tr("Tue","周二"),tr("Wed","周三"),tr("Thu","周四"),
        tr("Fri","周五"),tr("Sat","周六"),tr("Sun","周日")).mapIndexed {index,label->label to (values.getOrNull(index) ?: 0L)}

private val groupChartColors=listOf(Color(0xFF8BC5AC),Color(0xFFC2B496),Color(0xFFA4B4AC),
    Color(0xFF7CADA8),Color(0xFFC6A899),Color(0xFF94A7B8),Color(0xFFAD9CA4))

/** Show spending for the selected group card. */
@Composable
internal fun GroupCardExpenseChart(values: List<Pair<String,Long>>,weekly: Boolean,modifier: Modifier = Modifier,
    ink: Color = MaterialTheme.colorScheme.onSurface) {
    val parts=remember(values,weekly) {groupCardChartParts(values,weekly)}
    val total=parts.sumOf {it.cents}
    val description=parts.joinToString {it.label+": "+groupCardAmount(it.cents)+" ("+it.percent+"%)"}
    BoxWithConstraints(modifier.testTag("group-card-chart").semantics {contentDescription=description}) {
        val diameter=minOf(maxHeight,maxWidth*(if(weekly).32f else .4f),112.dp)
        Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(diameter).testTag(if(weekly)"member-week-donut" else "group-member-donut"),
                contentAlignment=Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke=size.minDimension*.17f
                    val inset=stroke/2
                    val arcSize=Size(size.width-stroke,size.height-stroke)
                    drawArc(ink.copy(alpha=.13f),0f,360f,false,Offset(inset,inset),arcSize,style=Stroke(stroke))
                    var start=-90f
                    parts.forEachIndexed {index,part->
                        if(part.cents>0 && total>0) {
                            val sweep=(part.cents.toDouble()/total*360).toFloat()
                            drawArc(groupChartColors[index%groupChartColors.size],start,sweep.coerceAtLeast(0f),false,
                                Offset(inset,inset),arcSize,style=Stroke(stroke))
                            start+=sweep
                        }
                    }
                }
                Column(Modifier.fillMaxWidth(.62f),horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    BasicText(if(weekly)tr("This week","本周") else tr("Total","总消费"),
                        style=MaterialTheme.typography.labelSmall.copy(color=ink,lineHeight=10.sp),
                        maxLines=1,softWrap=false,autoSize=TextAutoSize.StepBased(minFontSize=6.sp,maxFontSize=8.sp))
                    BasicText(groupCardAmount(total),style=MaterialTheme.typography.labelLarge.copy(color=ink,fontWeight=FontWeight.Medium),
                        maxLines=1,softWrap=false,autoSize=TextAutoSize.StepBased(minFontSize=7.sp,maxFontSize=13.sp),
                        modifier=Modifier.testTag("group-chart-total"))
                }
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(if(weekly)5.dp else 7.dp)) {
                if(parts.isEmpty())Text(tr("No expenses yet","暂无消费记录"),color=ink,
                    style=MaterialTheme.typography.labelSmall)
                if(weekly)parts.withIndex().toList().chunked(2).forEach {row->
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        row.forEach { (index,part)->ChartLegend(part,index,true,Modifier.weight(1f),ink) }
                        if(row.size==1)Spacer(Modifier.weight(1f))
                    }
                } else parts.forEachIndexed {index,part->ChartLegend(part,index,false,Modifier.fillMaxWidth(),ink)}
            }
        }
    }
}

@Composable
private fun ChartLegend(part: GroupCardChartPart,index: Int,weekly: Boolean,modifier: Modifier,ink: Color) {
    Row(modifier,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(if(weekly)4.dp else 6.dp)) {
        Box(Modifier.size(if(weekly)5.dp else 8.dp).background(groupChartColors[index%groupChartColors.size],CircleShape))
        Text(if(!weekly && part.label=="Others")tr("Others","其他") else part.label,Modifier.weight(1f),color=ink,
            style=MaterialTheme.typography.labelSmall,
            fontSize=if(weekly)9.sp else 10.sp,lineHeight=if(weekly)12.sp else 14.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
        Text(part.percent.toString()+"%",color=ink,fontWeight=FontWeight.SemiBold,
            style=MaterialTheme.typography.labelSmall,
            fontSize=if(weekly)9.sp else 10.sp,lineHeight=if(weekly)12.sp else 14.sp,maxLines=1)
    }
}
