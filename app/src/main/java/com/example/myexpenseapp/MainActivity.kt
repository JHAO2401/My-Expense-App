package com.example.myexpenseapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.example.myexpenseapp.ui.components.LocalMediaContentState
import com.example.myexpenseapp.ui.components.installMooOnLaunch
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.components.LiveChatProvider
import com.example.myexpenseapp.ui.components.RemoteLoadEffect
import com.example.myexpenseapp.ui.components.RemoteLoadingSkeleton
import com.example.myexpenseapp.ui.components.SkeletonLayout
import com.example.myexpenseapp.ui.components.rememberRemoteContentState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.ui.screens.AddTransactionScreen
import com.example.myexpenseapp.ui.screens.BillsScreen
import com.example.myexpenseapp.ui.screens.FinanceManagementScreen
import com.example.myexpenseapp.ui.screens.WalletCardAction
import com.example.myexpenseapp.ui.screens.WalletCardsScreen
import com.example.myexpenseapp.ui.screens.GroupsScreen
import com.example.myexpenseapp.ui.screens.HomeScreen
import com.example.myexpenseapp.ui.screens.MainNavigationFrame
import com.example.myexpenseapp.ui.screens.LoginScreen
import com.example.myexpenseapp.ui.screens.ProfileScreen
import com.example.myexpenseapp.ui.screens.ReceiptScannerScreen
import com.example.myexpenseapp.ui.screens.ReportsScreen
import com.example.myexpenseapp.ui.screens.SmartFeaturesScreen
import com.example.myexpenseapp.ui.screens.SplitBillScreen
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.CancellationException
import com.example.myexpenseapp.data.remote.CloudMediaRepository
import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import androidx.compose.ui.platform.LocalContext
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.remote.SupabaseAuthRepository
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.coroutines.launch

/** Host app navigation and password reset links. */
class MainActivity : ComponentActivity() {
    private var recoveryLink by mutableStateOf<String?>(null)
    /** Handle a password reset link received by the app. */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val link=intent.data?.toString()
        if(com.example.myexpenseapp.data.remote.isPasswordRecoveryLink(link))recoveryLink=link
    }
    /** Prepare and display the main app screen. */
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_MyExpenseApp)
        super.onCreate(savedInstanceState)
        AppSettings.init(this)
        SupabaseClientProvider.initialize(this)
        val link=intent.data?.toString()
        if(com.example.myexpenseapp.data.remote.isPasswordRecoveryLink(link))recoveryLink=link
        enableEdgeToEdge()
        setContent {
            val systemInDark = isSystemInDarkTheme()
            val isDark = AppSettings.isDarkTheme(systemInDark)
            MyExpenseAppTheme(darkTheme = isDark) {
                AppFeedbackProvider { AppRoot(recoveryLink) {recoveryLink=null} }
            }
        }
        installMooOnLaunch(restored=savedInstanceState!=null)
    }
}

@Composable
private fun AppRoot(recoveryLink: String?=null,onRecoveryClosed: ()->Unit={}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf<AppUser?>(null) }
    var isSessionChecked by remember { mutableStateOf(false) }
    var userDestination by rememberSaveable { mutableStateOf(UserDestination.HOME) }
    var financeManagementInitialTab by rememberSaveable { mutableStateOf(0) }
    var financeEditTransactionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var walletCardAction by rememberSaveable { mutableStateOf(WalletCardAction.SETTINGS) }
    var transactionReturnDestination by rememberSaveable { mutableStateOf(UserDestination.FINANCE_MANAGEMENT) }
    var walletCardActionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var requestedSharedGroup by rememberSaveable { mutableStateOf<Long?>(null) }
    var requestedSplitOwner by rememberSaveable { mutableStateOf<Long?>(null) }
    var requestedSplitId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(currentUser?.id) {
        com.example.myexpenseapp.data.entity.SplitSessionNavigation.request.collect { request ->
            if(request!=null && request.userId==currentUser?.id) {
                requestedSplitOwner=request.key.ownerId
                requestedSplitId=request.key.billId
                userDestination=UserDestination.SPLIT_BILL
                com.example.myexpenseapp.data.entity.SplitSessionNavigation.request.value=null
            }
        }
    }
    val openSavedSplit: (Long?) -> Unit = { groupId ->
        if (groupId == null) {
            financeManagementInitialTab = 0
            userDestination = UserDestination.FINANCE_MANAGEMENT
        } else {
            requestedSharedGroup = groupId
            userDestination = UserDestination.GROUPS
        }
    }
    var requestFriendQrScan by rememberSaveable { mutableStateOf(false) }
    val launchFriendQrScan = {
        requestFriendQrScan = true
        userDestination = UserDestination.GROUPS
    }

    LaunchedEffect(Unit) {
        AppSettings.refreshExchangeRates(context)
    }

    // Recovery links own the authentication flow until the password has been updated.
    LaunchedEffect(recoveryLink) {
        if(recoveryLink!=null) {isSessionChecked=true;return@LaunchedEffect}
        val recoveredUser = try {
            SupabaseAuthRepository.restoreAppUser(context)
        } catch (_: Exception) {
            null
        }
        currentUser = recoveredUser
        isSessionChecked = true
    }

    val activeUserId = currentUser?.id
    val mediaState = rememberRemoteContentState(activeUserId)
    RemoteLoadEffect(mediaState,enabled=activeUserId!=null && recoveryLink==null) {
        val id = activeUserId ?: return@RemoteLoadEffect
        mediaState.load(
            fetch = {
                try {
                    CloudMediaRepository.sync(context, id)
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (exception: Exception) {
                    AppSettings.mediaSyncError = AppSettings.tr(
                        "Media has not finished syncing. Check your connection and retry.",
                        "媒体尚未完成同步，请检查网络后重试。"
                    )
                    throw exception
                }
            },
            publish = { AppSettings.mediaSyncError = null }
        )
    }

    val logout: () -> Unit = {
        scope.launch {
            try { SupabaseAuthRepository.signOut() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* The local session is cleared by signOut's finally block. */ }
            finally {
                AppSettings.clearSession(context)
                currentUser = null
                userDestination = UserDestination.HOME
            }
        }
    }

    if(recoveryLink!=null) {
        com.example.myexpenseapp.ui.screens.ResetPasswordScreen(
            recoveryLink=recoveryLink,onBack={currentUser=null;AppSettings.clearSession(context);onRecoveryClosed()},
            onFinished={currentUser=null;AppSettings.clearSession(context);onRecoveryClosed()})
        return
    }

    CompositionLocalProvider(LocalMediaContentState provides mediaState) {
    if (!isSessionChecked) {
        RemoteLoadingSkeleton(SkeletonLayout.HOME)
    } else {
        val user = currentUser
        when {
            user == null -> {
                LoginScreen(
                    onLogin = {
                        SupabaseAuthRepository.rememberUser(context, it)
                        currentUser = it
                        userDestination = UserDestination.HOME
                    }
                )
            }

            else -> LiveChatProvider(user) {
                MainNavigationFrame(
                    pageSwipesEnabled = userDestination in setOf(UserDestination.HOME, UserDestination.GROUPS,
                        UserDestination.BILLS, UserDestination.PROFILE),
                    visible = userDestination in setOf(UserDestination.HOME, UserDestination.GROUPS,
                        UserDestination.BILLS, UserDestination.PROFILE),
                    selectedIndex = when (userDestination) {
                        UserDestination.GROUPS -> 1
                        UserDestination.BILLS -> 2
                        UserDestination.PROFILE, UserDestination.SMART_FEATURES -> 3
                        else -> 0
                    },
                    onItemClick = { index ->
                        userDestination = when (index) {
                            1 -> UserDestination.GROUPS
                            2 -> UserDestination.BILLS
                            3 -> UserDestination.PROFILE
                            else -> UserDestination.HOME
                        }
                    },
                    onScan = { userDestination = UserDestination.SCANNER },
                    onScanQr = launchFriendQrScan,
                    onReceiptCodeScan = { userDestination = UserDestination.RECEIPT_CODE }
                ) {
                when (userDestination) {
                    UserDestination.HOME -> HomeScreen(
                        user = user,
                        onSplitBill = {
                            userDestination = UserDestination.SPLIT_BILL
                        },
                        onBottomNavItem = { index ->
                            userDestination = when (index) {
                                1 -> UserDestination.GROUPS
                                2 -> UserDestination.BILLS
                                3 -> UserDestination.PROFILE
                                else -> UserDestination.HOME
                            }
                        },
                        onScan = { userDestination = UserDestination.SCANNER },
                        onReceiptCodeScan = { userDestination = UserDestination.RECEIPT_CODE },
                        onScanQr = launchFriendQrScan,
                        onReports = { userDestination = UserDestination.REPORTS },
                        onAddExpense = {
                            transactionReturnDestination = UserDestination.HOME
                            userDestination = UserDestination.ADD_TRANSACTION
                        },
                        onAddCard = {
                            walletCardAction = WalletCardAction.ADD
                            walletCardActionId = null
                            userDestination = UserDestination.WALLET_CARDS
                        },
                        onCardSettings = { walletId ->
                            walletCardAction = WalletCardAction.SETTINGS
                            walletCardActionId = walletId
                            userDestination = UserDestination.WALLET_CARDS
                        },
                        onMyExpenses = {
                            financeManagementInitialTab = 0
                            userDestination = UserDestination.FINANCE_MANAGEMENT
                        },
                        onEditRecord = { id ->
                            financeEditTransactionId = id
                            financeManagementInitialTab = 0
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
                        onScan = { userDestination = UserDestination.SCANNER },
                        onReceiptCodeScan = { userDestination = UserDestination.RECEIPT_CODE },
                        onScanQr = launchFriendQrScan,
                        openQrScannerRequest = requestFriendQrScan,
                        onQrScannerRequestHandled = { requestFriendQrScan = false },
                        initialGroupId = requestedSharedGroup,
                        onInitialGroupHandled = { requestedSharedGroup = null },
                        onSplitSaved = openSavedSplit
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
                        onScan = { userDestination = UserDestination.SCANNER },
                        onReceiptCodeScan = { userDestination = UserDestination.RECEIPT_CODE },
                        onScanQr = launchFriendQrScan
                    )

                    UserDestination.REPORTS -> ReportsScreen(
                        user = user,
                        onBack = { userDestination = UserDestination.HOME }
                    )

                    UserDestination.SMART_FEATURES -> SmartFeaturesScreen(
                        userId = user.id,
                        onBack = { userDestination = UserDestination.PROFILE },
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
                        onReceiptCodeScan = { userDestination = UserDestination.RECEIPT_CODE },
                        onScanQr = launchFriendQrScan,
                        onSmartFeatures = { userDestination = UserDestination.SMART_FEATURES },
                        onFinanceManagement = { financeManagementInitialTab = 0; userDestination = UserDestination.FINANCE_MANAGEMENT },
                        onUserUpdated = { currentUser = it },
                        onLogout = logout
                    )

                    UserDestination.SCANNER, UserDestination.RECEIPT_CODE -> ReceiptScannerScreen(
                        user = user,
                        startWithCode = userDestination == UserDestination.RECEIPT_CODE,
                        onClose = { userDestination = UserDestination.HOME },
                        onSplitSaved = openSavedSplit,
                        onExpenseSaved = {
                            financeManagementInitialTab = 0
                            userDestination = UserDestination.FINANCE_MANAGEMENT
                        }
                    )

                    UserDestination.SPLIT_BILL -> SplitBillScreen(
                        user = user,
                        initialJoin = requestedSplitOwner?.let { owner -> requestedSplitId?.let { com.example.myexpenseapp.data.entity.SplitSessionKey(owner,it) } },
                        onBack = { requestedSplitOwner=null;requestedSplitId=null;userDestination = UserDestination.HOME },
                        onSaved = { groupId -> requestedSplitOwner=null;requestedSplitId=null;openSavedSplit(groupId) }
                    )

                    UserDestination.WALLET_CARDS -> WalletCardsScreen(
                        user = user,
                        initialAction = walletCardAction,
                        initialWalletId = walletCardActionId,
                        onBack = { userDestination = UserDestination.HOME }
                    )

                    UserDestination.FINANCE_MANAGEMENT -> FinanceManagementScreen(
                        user = user,
                        initialTab = financeManagementInitialTab,
                        initialEditTransactionId = financeEditTransactionId,
                        onInitialEditHandled = { financeEditTransactionId = null },
                        onBack = { userDestination = UserDestination.PROFILE },
                        onAddTransaction = {
                            transactionReturnDestination = UserDestination.FINANCE_MANAGEMENT
                            userDestination = UserDestination.ADD_TRANSACTION
                        }
                    )

                    UserDestination.ADD_TRANSACTION -> AddTransactionScreen(
                        userId = user.id,
                        onTransactionSaved = { userDestination = transactionReturnDestination },
                        onBack = { userDestination = transactionReturnDestination }
                    )
                }
                }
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
    RECEIPT_CODE,
    SPLIT_BILL,
    ADD_TRANSACTION,
    WALLET_CARDS,
    FINANCE_MANAGEMENT
}
