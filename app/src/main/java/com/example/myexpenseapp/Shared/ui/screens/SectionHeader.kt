package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.MooOnActionLabel
import com.example.myexpenseapp.ui.components.MooOnFlourish
import com.example.myexpenseapp.ui.components.OutlinedButton
import kotlin.math.ceil

/** Show a section heading and its actions. */
@Composable
internal fun MooOnSectionHeader(title: String,action: String?=null,onAction: (()->Unit)?=null,
    modifier: Modifier=Modifier,detail: String?=null,actionEnabled: Boolean=true) {
    Row(modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
        Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
            BoxWithConstraints(Modifier.weight(1f,fill=false)) {
                val density=LocalDensity.current
                val lines=if(density.fontScale>1.3f)2 else 1
                val measurer=rememberTextMeasurer()
                val colors=MaterialTheme.colorScheme
                val base=MaterialTheme.typography.titleLarge.copy(fontWeight=FontWeight.ExtraBold,color=colors.onSurface)
                fun measure(font: Int)=measurer.measure(buildAnnotatedString {
                    append(title)
                    if(detail!=null) {
                        append(" ")
                        withStyle(SpanStyle(fontSize=(font*.75f).sp,fontWeight=FontWeight.Medium,color=colors.onSurfaceVariant)) {append(detail)}
                    }
                },style=base.copy(fontSize=font.sp,lineHeight=(font*1.3f).sp),maxLines=lines,softWrap=lines>1,
                    constraints=Constraints(maxWidth=(constraints.maxWidth-2).coerceAtLeast(0)))
                val measured=(20 downTo 10).asSequence().map(::measure).firstOrNull {!it.hasVisualOverflow} ?: measure(10)
                // Fit the actual lines, with two pixels of rounding room for the final glyph.
                val pixels=(ceil((0 until measured.lineCount).maxOfOrNull {measured.getLineRight(it)} ?: 0f).toInt()+2)
                    .coerceAtMost(constraints.maxWidth)
                BasicText(measured.layoutInput.text,
                    Modifier.width(with(density){pixels.toDp()}).semantics {heading()}.testTag("section-heading-"+title),
                    maxLines=lines,softWrap=lines>1,style=measured.layoutInput.style)
            }
            MooOnFlourish(Modifier.size(18.dp).testTag("section-flourish-"+title))
        }
        if(action!=null)OutlinedButton(onClick={onAction?.invoke()},enabled=actionEnabled,
            modifier=Modifier.heightIn(min=36.dp).widthIn(min=84.dp,max=120.dp),shape=RoundedCornerShape(20.dp),
            contentPadding=PaddingValues(horizontal=10.dp,vertical=2.dp),
            border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),
            colors=ButtonDefaults.outlinedButtonColors(containerColor=MaterialTheme.colorScheme.primaryContainer,
                contentColor=MaterialTheme.colorScheme.onSurface)) {MooOnActionLabel(action)}
    }
}

/** Show a category heading with its add action. */
@Composable
internal fun CategorySectionHeader(count: Int,limit: Int,onAdd: ()->Unit) {
    MooOnSectionHeader(tr("Categories","分类"),action=tr("Add","添加"),onAction=onAdd,
        detail=count.toString()+"/"+limit,actionEnabled=count<limit)
}
