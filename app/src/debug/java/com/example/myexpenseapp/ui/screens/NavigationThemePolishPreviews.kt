package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Navigation icon and label alignment",widthDp=390,heightDp=440,showBackground=true)
@Composable
private fun NavigationAlignmentPreview() {
    MyExpenseAppTheme(appearance=AppearanceStyle.CREAM) {AppFeedbackProvider {
        Column(Modifier.fillMaxSize()) {
            listOf(AppearanceStyle.CREAM to 1f,AppearanceStyle.GOLD to 1f,AppearanceStyle.GOLD to 1.6f).forEach { (style,scale)->
                MyExpenseAppTheme(appearance=style) {
                    val density=LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density,scale)) {
                        Box(Modifier.fillMaxWidth().weight(1f).background(MaterialTheme.colorScheme.background)) {
                            MainNavigationFrame(true,0,{},{},{},{}) {}
                        }
                    }
                }
            }
        }
    }}
}

@Preview(name="Light and dark theme colours",widthDp=390,heightDp=620,showBackground=true)
@Composable
private fun AppearanceModesPreview() {
    MyExpenseAppTheme(appearance=AppearanceStyle.GOLD) {AppFeedbackProvider {MooOnAppearanceDialog {}}}
}
