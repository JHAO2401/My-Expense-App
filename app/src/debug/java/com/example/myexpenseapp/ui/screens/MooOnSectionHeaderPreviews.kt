package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="All section headings · cream / gold / deep blue large type",widthDp=960,heightDp=740)
@Composable
internal fun MooOnSectionHeaderPreview() {
    Row(Modifier.fillMaxSize()) {
        listOf(AppearanceStyle.CREAM to 1f,AppearanceStyle.GOLD to 1f,AppearanceStyle.NAVY to 1.6f).forEach {(style,font)->
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,font)) {
                MyExpenseAppTheme(appearance=style) {
                    Surface(Modifier.weight(1f).fillMaxHeight(),color=MaterialTheme.colorScheme.background) {
                        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                            Text(style.english,style=MaterialTheme.typography.labelLarge)
                            CategorySectionHeader(5,8,{})
                            SectionHeader("Budgets","Add",{})
                            SectionHeader("Savings goals","Add",{})
                            SectionHeader("Quick access")
                            SectionHeader("Recent Activity","View all",{})
                            SectionHeader("Income & Spending Trend")
                            SectionHeader("Income & expense records","Add record",{})
                            SectionHeader("预算","添加",{})
                        }
                    }
                }
            }
        }
    }
}
