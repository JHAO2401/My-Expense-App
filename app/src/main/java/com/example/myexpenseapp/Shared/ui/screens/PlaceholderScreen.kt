package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.myexpenseapp.ui.components.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.myexpenseapp.ui.components.mooOnBackground
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.theme.ExpenseLavender
import com.example.myexpenseapp.ui.theme.ExpenseTheme

/** Show a temporary page for an unfinished destination. */
@Composable
internal fun PlaceholderScreen(
    title: String,
    subtitle: String,
    icon: ExpenseIcon,
    body: String,
    user: AppUser? = null,
    selectedIndex: Int,
    navItems: List<ExpenseNavItem>,
    onBottomNavItem: (Int) -> Unit,
    onCenterAction: () -> Unit,
    onQrScanAction: () -> Unit = {},
    onLogout: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        Box(
            modifier = modifier
                .fillMaxSize()
                .mooOnBackground()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .align(androidx.compose.ui.Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(PaddingValues(start = 20.dp, top = 36.dp, end = 20.dp, bottom = 132.dp)),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                ScreenHeader(title = title, subtitle = subtitle, icon = icon)
                EmptyState(icon = icon, title = tr("Your $title space","你的$title"+"空间"), body = body)

                if (user != null) {
                    ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = tr("Signed in as","当前登录账号"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = user.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (title == "Profile" && onLogout != null) {
                    Button(
                        onClick = onLogout,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ExpenseIcon(icon = ExpenseIcon.Logout, modifier = Modifier.padding(end = 8.dp), tint = Color.White)
                        Text(tr("Sign out","退出登录"))
                    }
                } else {
                    TextButton(onClick = onCenterAction, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Open quick add","快速添加"))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                ExpenseBottomBar(
                    items = navItems,
                    selectedIndex = selectedIndex,
                    onItemClick = onBottomNavItem,
                    onCenterClick = onCenterAction,
                    onQrScanClick = onQrScanAction,
                    centerLabel = "Scan"
                )
            }
        }
    }
}
