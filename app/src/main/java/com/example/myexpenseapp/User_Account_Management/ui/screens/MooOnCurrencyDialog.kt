package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.CurrencyInfo
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.AppDialog
import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette

/** Choose the currency used to display money. */
@Composable
internal fun MooOnCurrencyDialog(onDismiss: ()->Unit,onSelected: (CurrencyInfo)->Unit,
    modifier: Modifier=Modifier,selectedCode: String=AppSettings.currentCurrency.code,
    ratesDate: String?=AppSettings.exchangeRatesDate,
    availableCodes: Set<String> = AppSettings.SUPPORTED_CURRENCIES.filter {AppSettings.hasExchangeRate(it.code)}.map {it.code}.toSet()) {
    val p=LocalMooOnPalette.current
    AppDialog(onDismiss) {
        MooOnDialogFrame(title={Text(tr("Select Currency","选择货币"))},onClose=onDismiss,
            modifier=modifier.testTag("currency-picker"),bodyModifier=Modifier.testTag("currency-list"),
            actions={Button(onClick=onDismiss,modifier=Modifier.fillMaxWidth().testTag("currency-done")) {
                Text(tr("Done","完成"))
            }}) {
            Text(if(ratesDate==null)tr("Exchange rates loading or unavailable","汇率加载中或暂不可用")
                else tr("Reference rates: "+ratesDate,"参考汇率日期："+ratesDate),
                style=MaterialTheme.typography.labelSmall,color=p.muted)
            // The frame owns scrolling; this content must report its full height.
            Column(Modifier.fillMaxWidth().selectableGroup(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                AppSettings.SUPPORTED_CURRENCIES.forEach {currency->
                    val selected=selectedCode==currency.code
                    val available=currency.code in availableCodes
                    val ink=if(selected)p.onAccent else if(available)p.ink else p.muted
                    Surface(Modifier.fillMaxWidth().testTag("currency-option-"+currency.code)
                        .selectable(selected,enabled=available,role=Role.RadioButton,onClick={onSelected(currency)}),
                        shape=RoundedCornerShape(14.dp),
                        color=if(selected)p.accent else if(available)p.surface else p.raised,
                        contentColor=ink,border=BorderStroke(1.dp,if(selected)p.accent else p.softLine)) {
                        Row(Modifier.padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,
                            horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Text(currency.flag,fontSize=22.sp)
                            Column(Modifier.weight(1f)) {
                                Text(currency.code+" ("+currency.symbol+")",fontWeight=FontWeight.Bold,
                                    style=MaterialTheme.typography.bodyMedium,color=ink)
                                Text(currency.displayName,style=MaterialTheme.typography.bodySmall,color=ink)
                                if(!available)Text(tr("Rate unavailable","汇率暂不可用"),
                                    style=MaterialTheme.typography.labelSmall,color=ink)
                            }
                            Box(Modifier.size(20.dp),contentAlignment=Alignment.Center) {
                                if(selected)Icon(Icons.Outlined.Check,tr("Selected","已选择"),tint=ink)
                            }
                        }
                    }
                }
            }
        }
    }
}
