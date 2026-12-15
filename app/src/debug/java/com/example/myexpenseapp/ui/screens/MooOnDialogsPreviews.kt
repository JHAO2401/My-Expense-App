package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.*
import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.OutlinedTextField
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Illustrated dialogs · Blue and Cocoa",widthDp=800,heightDp=820)
@Composable
private fun MooOnDialogsPreview() {
    Row(Modifier.fillMaxSize()) {
        listOf(AppearanceStyle.ICE,AppearanceStyle.COCOA).forEach {style->
            Box(Modifier.weight(1f).fillMaxHeight()) {
                MyExpenseAppTheme(appearance=style) {
                    Box(Modifier.fillMaxSize().mooOnBackground()) {
                        MooOnDialogFrame(title={Text("Record details")},onClose={},art=MooOnDialogArt.RECORD,
                            actions={MooOnDialogActions(primary={Button(onClick={}) {Text("Done")}})}) {
                            MooOnDialogBanner("Bills") {Icon(Icons.Outlined.ShoppingBag,null,Modifier.size(32.dp))}
                            MooOnDialogDetailRow(Icons.Outlined.Payments,"Amount","−RM 50.00",MaterialTheme.colorScheme.error)
                            MooOnDialogDetailRow(Icons.Outlined.Sell,"Category","Bills")
                            MooOnDialogDetailRow(Icons.Outlined.CalendarMonth,"Date","Nov 23, 2026")
                            MooOnDialogDetailRow(Icons.Outlined.Schedule,"Time","7:24 PM",divider=false)
                        }
                    }
                }
            }
        }
    }
}

@Preview(name="Seven dialog palettes",widthDp=1260,heightDp=1260)
@Composable
private fun MooOnDialogPalettesPreview() {
    Column(Modifier.fillMaxSize()) {
        AppearanceStyle.entries.chunked(4).forEach {row->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                row.forEach {style->
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        MyExpenseAppTheme(appearance=style) {
                            Box(Modifier.fillMaxSize().mooOnBackground()) {
                                MooOnDialogFrame(title={Text("Savings goal")},onClose={},art=MooOnDialogArt.SAVINGS,
                                    actions={MooOnDialogActions(primary={Button(onClick={}) {Text("Save")}},
                                        secondary={OutlinedButton(onClick={}) {Text("Cancel")}})}) {
                                    OutlinedTextField("New laptop",{},label={Text("Goal name")},modifier=Modifier.fillMaxWidth())
                                    OutlinedTextField("2,500.00",{},label={Text("Amount (RM)")},modifier=Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
