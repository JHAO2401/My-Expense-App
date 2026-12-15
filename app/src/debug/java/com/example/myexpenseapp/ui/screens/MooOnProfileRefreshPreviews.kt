package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.MooOnAvatarFrame
import com.example.myexpenseapp.ui.components.MooOnAvatarPreset
import com.example.myexpenseapp.ui.components.MooOnLoadingAnimation
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Home and profile frames · cream / blue / brown / deep blue",widthDp=1440,heightDp=900)
@Composable
internal fun MooOnProfileRefreshPreview() {
    Row(Modifier.fillMaxSize()) {
        listOf(AppearanceStyle.CREAM,AppearanceStyle.ICE,AppearanceStyle.COCOA,AppearanceStyle.NAVY).forEach {style->
            MyExpenseAppTheme(appearance=style) {
                Surface(Modifier.weight(1f).fillMaxHeight(),color=MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        SectionHeader("Income & expense records","Add record",{})
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                            MooOnAvatarFrame({}) {MooOnAvatarPreset("🐱")}
                            Text("Moo On",style=MaterialTheme.typography.titleLarge)
                        }
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            MooOnAvatarFrame({},compact=true) {MooOnAvatarPreset("🐱",size=26.dp)}
                            Column {Text("Hello, JHAO",style=MaterialTheme.typography.titleMedium)
                                Text("Thursday, 26 Nov",style=MaterialTheme.typography.bodySmall)}
                        }
                        ProfileMoneySummary(120.0,61.2,false,false,{},{})
                        ProfileMoneySummary(120.0,61.2,true,false,{},{})
                        MooOnLoadingAnimation(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Preview(name="Logout and delete icons · all four dark palettes",widthDp=1440,heightDp=230)
@Composable
internal fun MooOnProfileActionContrastPreview() {
    Row(Modifier.fillMaxSize()) {
        AppearanceStyle.entries.filter {it.dark}.forEach {style->
            MyExpenseAppTheme(appearance=style) {
                Surface(Modifier.weight(1f).fillMaxHeight(),color=MaterialTheme.colorScheme.background) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(style.english,style=MaterialTheme.typography.titleMedium)
                        SettingsRowItem("Log Out",ExpenseIcon.Logout,MaterialTheme.colorScheme.error,
                            com.example.myexpenseapp.ui.theme.ExpenseRedSoft,isDestructive=true,onClick={})
                        SettingsRowItem("Delete Account",ExpenseIcon.Delete,MaterialTheme.colorScheme.error,
                            com.example.myexpenseapp.ui.theme.ExpenseRedSoft,isDestructive=true,onClick={})
                    }
                }
            }
        }
    }
}
