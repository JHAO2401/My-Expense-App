package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Group member expense donut",widthDp=360,heightDp=440)
@Preview(name="Donut cards at large text",widthDp=320,heightDp=540,fontScale=1.6f)
@Composable
private fun GroupCardChartPreview() {
    MyExpenseAppTheme(darkTheme=true) {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                GroupBudgetCard(1,"GOLD",60000,1250,
                    listOf("JHAO" to 680L,"JUNHAO" to 570L),onOpen={},initiallyFlipped=true)
                GroupBudgetCard(1,"JHAO · GOLD",10000,680,
                    groupWeekChart(listOf(150L,0L,200L,80L,0L,250L,0L)),
                    memberId=1,onOpen={},initiallyFlipped=true)
            }
        }
    }
}
