package com.example.myexpenseapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.UserRole
import com.example.myexpenseapp.ui.screens.AddTransactionScreen
import com.example.myexpenseapp.ui.screens.AdminGroupsScreen
import com.example.myexpenseapp.ui.screens.AdminScreen
import com.example.myexpenseapp.ui.screens.AdminUsersScreen
import com.example.myexpenseapp.ui.screens.AdminTransactionsScreen
import com.example.myexpenseapp.ui.screens.BillsScreen
import com.example.myexpenseapp.ui.screens.ExpenseIcon
import com.example.myexpenseapp.ui.screens.ExpenseNavItem
import com.example.myexpenseapp.ui.screens.FinanceManagementScreen
import com.example.myexpenseapp.ui.screens.GroupsScreen
import com.example.myexpenseapp.ui.screens.HomeScreen
import com.example.myexpenseapp.ui.screens.LoginScreen
import com.example.myexpenseapp.ui.screens.PlaceholderScreen
import com.example.myexpenseapp.ui.screens.ProfileScreen
import com.example.myexpenseapp.ui.screens.ReceiptScannerScreen
import com.example.myexpenseapp.ui.screens.ReportsScreen
import com.example.myexpenseapp.ui.screens.SmartFeaturesScreen
import com.example.myexpenseapp.ui.screens.SplitBillScreen
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.remote.SupabaseAuthRepository
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppSettings.init(this)
        enableEdgeToEdge()
        setContent {
            val systemInDark = isSystemInDarkTheme()
            val isDark = AppSettings.isDarkTheme(systemInDark)
            MyExpenseAppTheme(darkTheme = isDark) {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf<AppUser?>(null) }
    var isSessionChecked by remember { mutableStateOf(false) }
    var userDestination by remember { mutableStateOf(UserDestination.HOME) }
    var financeManagementInitialTab by remember { mutableStateOf(0) }
    var adminDestination by remember { mutableStateOf(AdminDestination.DASHBOARD) }

    LaunchedEffect(Unit) {
        AppSettings.refreshExchangeRates(context)
    }

    // Restore the Supabase Auth session and load this user's cloud profile.
    LaunchedEffect(Unit) {
        val recoveredUser = try {
            SupabaseAuthRepository.currentAppUser()
        } catch (_: Exception) {
            null
        }
        currentUser = recoveredUser
        val user = recoveredUser
        if (user != null) {
            if (user.role == UserRole.ADMIN) {
                adminDestination = AdminDestination.DASHBOARD
            } else {
                userDestination = UserDestination.HOME
            }
        }
        isSessionChecked = true
    }

    val logout = {
        scope.launch { runCatching { SupabaseAuthRepository.signOut() } }
        AppSettings.clearSession(context)
        currentUser = null
        userDestination = UserDestination.HOME
        adminDestination = AdminDestination.DASHBOARD
    }

    if (!isSessionChecked) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    } else {
        val user = currentUser
        when {
            user == null -> {
                LoginScreen(
                    onLogin = {
                        currentUser = it
                        if (it.role == UserRole.ADMIN) {
                            adminDestination = AdminDestination.DASHBOARD
                        } else {
                            userDestination = UserDestination.HOME
                        }
                    }
                )
            }

            user.role == UserRole.ADMIN -> {
                when (adminDestination) {
                    AdminDestination.DASHBOARD -> AdminScreen(
                        user = user,
                        onBottomNavItem = { index ->
                            adminDestination = when (index) {
                                1 -> AdminDestination.USERS
                                2 -> AdminDestination.REPORTS
                                3 -> AdminDestination.PROFILE
                                else -> AdminDestination.DASHBOARD
                            }
                        },
                        onAddTransaction = { userDestination = UserDestination.ADD_TRANSACTION },
                        onManageUsers = { adminDestination = AdminDestination.USERS },
                        onManageGroups = { adminDestination = AdminDestination.GROUPS },
                        onReviewTransactions = { adminDestination = AdminDestination.TRANSACTIONS }
                    )

                    AdminDestination.TRANSACTIONS -> AdminTransactionsScreen(
                        currentAdmin = user,
                        onBack = { adminDestination = AdminDestination.DASHBOARD }
                    )

                    AdminDestination.USERS -> AdminUsersScreen(
                        currentAdmin = user,
                        onBack = { adminDestination = AdminDestination.DASHBOARD },
                        onBottomNavItem = { index ->
                            adminDestination = when (index) {
                                0 -> AdminDestination.DASHBOARD
                                2 -> AdminDestination.REPORTS
                                3 -> AdminDestination.PROFILE
                                else -> AdminDestination.USERS
                            }
                        },
                        onAddTransaction = { userDestination = UserDestination.ADD_TRANSACTION }
                    )

                    AdminDestination.GROUPS -> AdminGroupsScreen(
                        onBack = { adminDestination = AdminDestination.DASHBOARD },
                        onBottomNavItem = { index ->
                            adminDestination = when (index) {
                                0 -> AdminDestination.DASHBOARD
                                2 -> AdminDestination.REPORTS
                                3 -> AdminDestination.PROFILE
                                else -> AdminDestination.GROUPS
                            }
                        },
                        onAddTransaction = { userDestination = UserDestination.ADD_TRANSACTION }
                    )

                    AdminDestination.REPORTS -> ReportsScreen(
                        user = user,
                        adminMode = true,
                        onBack = { adminDestination = AdminDestination.DASHBOARD },
                        onBottomNavItem = { index ->
                            adminDestination = when (index) {
                                0 -> AdminDestination.DASHBOARD
                                1 -> AdminDestination.USERS
                                3 -> AdminDestination.PROFILE
                                else -> AdminDestination.REPORTS
                            }
                        },
                        onScan = { userDestination = UserDestination.SCANNER }
                    )

                    AdminDestination.FINANCE_MANAGEMENT -> FinanceManagementScreen(
                        user = user,
                        onBack = { adminDestination = AdminDestination.PROFILE },
                        onAddTransaction = { userDestination = UserDestination.ADD_TRANSACTION }
                    )

                    AdminDestination.SMART_FEATURES -> SmartFeaturesScreen(
                        userId = user.id,
                        onBack = { adminDestination = AdminDestination.PROFILE },
                        onBottomNavItem = { index ->
                            adminDestination = when (index) {
                                0 -> AdminDestination.DASHBOARD
                                1 -> AdminDestination.GROUPS
                                2 -> AdminDestination.REPORTS
                                else -> AdminDestination.PROFILE
                            }
                        },
                        onScan = { userDestination = UserDestination.SCANNER },
                        onExpenseInsightsClick = { adminDestination = AdminDestination.REPORTS }
                    )

                    AdminDestination.PROFILE -> ProfileScreen(
                        user = user,
                        onBack = { adminDestination = AdminDestination.DASHBOARD },
                        onBottomNavItem = { index ->
                            adminDestination = when (index) {
                                0 -> AdminDestination.DASHBOARD
                                1 -> AdminDestination.USERS
                                2 -> AdminDestination.REPORTS
                                else -> AdminDestination.PROFILE
                            }
                        },
                        onScan = { userDestination = UserDestination.SCANNER },
                        onSmartFeatures = { adminDestination = AdminDestination.SMART_FEATURES },
                        onFinanceManagement = { adminDestination = AdminDestination.FINANCE_MANAGEMENT },
                        onUserUpdated = { currentUser = it },
                        onLogout = logout
                    )
                }
            }

            else -> {
                when (userDestination) {
                    UserDestination.HOME -> HomeScreen(
                        user = user,
                        onAddTransaction = { userDestination = UserDestination.ADD_TRANSACTION },
                        onSplitBill = { userDestination = UserDestination.SPLIT_BILL },
                        onBottomNavItem = { index ->
                            userDestination = when (index) {
                                1 -> UserDestination.GROUPS
                                2 -> UserDestination.BILLS
                                3 -> UserDestination.PROFILE
                                else -> UserDestination.HOME
                            }
                        },
                        onScan = { userDestination = UserDestination.SCANNER },
                        onReports = { userDestination = UserDestination.REPORTS },
                        onMyExpenses = {
                            financeManagementInitialTab = 1
                            userDestination = UserDestination.FINANCE_MANAGEMENT
                        },
                        onGroups = { userDestination = UserDestination.GROUPS }
                    )

                    UserDestination.GROUPS -> GroupsScreen(
                        user = user,
                        onBack = { userDestination = UserDestination.HOME },
                        onBottomNavItem = { index ->
                            userDestination = when (index) {
                                0 -> UserDestination.HOME
                                2 -> UserDestination.BILLS
                                3 -> UserDestination.PROFILE
                                else -> UserDestination.GROUPS
                            }
                        },
                        onScan = { userDestination = UserDestination.SCANNER }
                    )

                    UserDestination.BILLS -> BillsScreen(
                        user = user,
                        onBack = { userDestination = UserDestination.HOME },
                        onBottomNavItem = { index ->
                            userDestination = when (index) {
                                0 -> UserDestination.HOME
                                1 -> UserDestination.GROUPS
                                3 -> UserDestination.PROFILE
                                else -> UserDestination.BILLS
                            }
                        },
                        onScan = { userDestination = UserDestination.SCANNER }
                    )

                    UserDestination.REPORTS -> ReportsScreen(
                        user = user,
                        onBack = { userDestination = UserDestination.HOME },
                        onBottomNavItem = { index ->
                            userDestination = when (index) {
                                0 -> UserDestination.HOME
                                1 -> UserDestination.GROUPS
                                2 -> UserDestination.BILLS
                                3 -> UserDestination.PROFILE
                                else -> UserDestination.REPORTS
                            }
                        },
                        onScan = { userDestination = UserDestination.SCANNER }
                    )

                    UserDestination.SMART_FEATURES -> SmartFeaturesScreen(
                        userId = user.id,
                        onBack = { userDestination = UserDestination.PROFILE },
                        onBottomNavItem = { index ->
                            userDestination = when (index) {
                                0 -> UserDestination.HOME
                                1 -> UserDestination.GROUPS
                                2 -> UserDestination.BILLS
                                3 -> UserDestination.PROFILE
                                else -> UserDestination.SMART_FEATURES
                            }
                        },
                        onScan = { userDestination = UserDestination.SCANNER },
                        onExpenseInsightsClick = { userDestination = UserDestination.REPORTS }
                    )

                    UserDestination.PROFILE -> ProfileScreen(
                        user = user,
                        onBack = { userDestination = UserDestination.HOME },
                        onBottomNavItem = { index ->
                            userDestination = when (index) {
                                0 -> UserDestination.HOME
                                1 -> UserDestination.GROUPS
                                2 -> UserDestination.BILLS
                                else -> UserDestination.PROFILE
                            }
                        },
                        onScan = { userDestination = UserDestination.SCANNER },
                        onSmartFeatures = { userDestination = UserDestination.SMART_FEATURES },
                        onFinanceManagement = { userDestination = UserDestination.FINANCE_MANAGEMENT },
                        onUserUpdated = { currentUser = it },
                        onLogout = logout
                    )

                    UserDestination.SCANNER -> ReceiptScannerScreen(
                        user = user,
                        onClose = { userDestination = UserDestination.HOME },
                        onScanCaptured = { userDestination = UserDestination.SPLIT_BILL },
                        onExpenseSaved = { userDestination = UserDestination.HOME }
                    )

                    UserDestination.SPLIT_BILL -> SplitBillScreen(
                        user = user,
                        onBack = { userDestination = UserDestination.HOME },
                        onCreateBillSuccess = { userDestination = UserDestination.BILLS }
                    )

                    UserDestination.FINANCE_MANAGEMENT -> FinanceManagementScreen(
                        user = user,
                        initialTab = financeManagementInitialTab,
                        onBack = { userDestination = UserDestination.PROFILE },
                        onAddTransaction = { userDestination = UserDestination.ADD_TRANSACTION }
                    )

                    UserDestination.ADD_TRANSACTION -> AddTransactionScreen(
                        userId = user.id,
                        onTransactionSaved = { userDestination = UserDestination.FINANCE_MANAGEMENT },
                        onBack = { userDestination = UserDestination.FINANCE_MANAGEMENT }
                    )
                }
            }
        }
    }
}

private enum class UserDestination {
    HOME,
    GROUPS,
    BILLS,
    REPORTS,
    SMART_FEATURES,
    PROFILE,
    SCANNER,
    SPLIT_BILL,
    ADD_TRANSACTION,
    FINANCE_MANAGEMENT
}

private enum class AdminDestination {
    DASHBOARD,
    USERS,
    GROUPS,
    TRANSACTIONS,
    REPORTS,
    PROFILE,
    FINANCE_MANAGEMENT,
    SMART_FEATURES
}
