package com.example.myexpenseapp.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.foundation.BorderStroke
import com.example.myexpenseapp.ui.components.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.PaddingValues
import com.example.myexpenseapp.ui.components.readableIconColour
import com.example.myexpenseapp.ui.components.MooOnFlourish
import com.example.myexpenseapp.ui.components.mooOnLift
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import com.example.myexpenseapp.ui.components.MooOnActionLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseInk
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpenseRed
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

/** List the icons used by expense screens. */
internal enum class ExpenseIcon {
    Wallet,
    Home,
    Groups,
    Bills,
    Profile,
    Dashboard,
    Users,
    Reports,
    Settings,
    Scan,
    QrCode,
    Add,
    Notification,
    ArrowUp,
    ArrowDown,
    ArrowForward,
    ArrowBack,
    ChevronRight,
    Restaurant,
    Transport,
    Shopping,
    Receipt,
    TrendingUp,
    Calendar,
    Category,
    Savings,
    Search,
    Logout,
    Delete,
    Check,
    Close,
    Lock,
    Email,
    Visibility,
    VisibilityOff,
    Manage,
    Flight,
    Lightning,
    Wifi,
    Sparkles,
    Language,
    Info,
    PersonAdd,
    House,
    Camera,
    Flash,
    Crop,
    Gallery,
    Work,
    Gift,
    Pets,
    Lifestyle,
    Swap
}

/** List the main app navigation destinations. */
internal data class ExpenseNavItem(
    val label: String,
    val icon: ExpenseIcon
)

/** Draw the selected app icon. */
@Composable
internal fun ExpenseIcon(
    icon: ExpenseIcon,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    Icon(
        imageVector = icon.toImageVector(),
        contentDescription = null,
        modifier = modifier,
        tint = tint
    )
}

private fun ExpenseIcon.toImageVector(): ImageVector = when (this) {
    ExpenseIcon.Wallet -> Icons.Outlined.AccountBalanceWallet
    ExpenseIcon.Home -> Icons.Outlined.Home
    ExpenseIcon.Groups -> Icons.Outlined.Groups
    ExpenseIcon.Bills -> Icons.AutoMirrored.Filled.ReceiptLong
    ExpenseIcon.Profile -> Icons.Outlined.Person
    ExpenseIcon.Dashboard -> Icons.Outlined.BarChart
    ExpenseIcon.Users -> Icons.Outlined.People
    ExpenseIcon.Reports -> Icons.Outlined.BarChart
    ExpenseIcon.Settings -> Icons.Outlined.Settings
    ExpenseIcon.Scan -> Icons.Outlined.QrCodeScanner
    ExpenseIcon.QrCode -> Icons.Outlined.QrCode2
    ExpenseIcon.Add -> Icons.Outlined.Add
    ExpenseIcon.Notification -> Icons.Outlined.NotificationsNone
    ExpenseIcon.ArrowUp -> Icons.Outlined.ArrowUpward
    ExpenseIcon.ArrowDown -> Icons.Outlined.ArrowDownward
    ExpenseIcon.ArrowForward -> Icons.Outlined.ArrowForward
    ExpenseIcon.ArrowBack -> Icons.Outlined.ArrowBack
    ExpenseIcon.ChevronRight -> Icons.Outlined.ChevronRight
    ExpenseIcon.Restaurant -> Icons.Outlined.Restaurant
    ExpenseIcon.Transport -> Icons.Outlined.DirectionsCar
    ExpenseIcon.Shopping -> Icons.Outlined.ShoppingBag
    ExpenseIcon.Receipt -> Icons.Outlined.Receipt
    ExpenseIcon.TrendingUp -> Icons.Outlined.TrendingUp
    ExpenseIcon.Calendar -> Icons.Outlined.CalendarToday
    ExpenseIcon.Category -> Icons.Outlined.Category
    ExpenseIcon.Savings -> Icons.Outlined.Savings
    ExpenseIcon.Search -> Icons.Outlined.Search
    ExpenseIcon.Logout -> Icons.Outlined.Logout
    ExpenseIcon.Delete -> Icons.Outlined.Delete
    ExpenseIcon.Check -> Icons.Outlined.CheckCircle
    ExpenseIcon.Close -> Icons.Outlined.Close
    ExpenseIcon.Lock -> Icons.Outlined.Lock
    ExpenseIcon.Email -> Icons.Outlined.Email
    ExpenseIcon.Visibility -> Icons.Outlined.Visibility
    ExpenseIcon.VisibilityOff -> Icons.Outlined.VisibilityOff
    ExpenseIcon.Manage -> Icons.Outlined.ManageAccounts
    ExpenseIcon.Flight -> Icons.Outlined.Flight
    ExpenseIcon.Lightning -> Icons.Outlined.Bolt
    ExpenseIcon.Wifi -> Icons.Outlined.Wifi
    ExpenseIcon.Sparkles -> Icons.Outlined.Tune
    ExpenseIcon.Language -> Icons.Outlined.Language
    ExpenseIcon.Info -> Icons.Outlined.Info
    ExpenseIcon.PersonAdd -> Icons.Outlined.PersonAdd
    ExpenseIcon.House -> Icons.Outlined.HomeWork
    ExpenseIcon.Camera -> Icons.Outlined.CameraAlt
    ExpenseIcon.Flash -> Icons.Outlined.FlashOn
    ExpenseIcon.Crop -> Icons.Outlined.Crop
    ExpenseIcon.Gallery -> Icons.Outlined.Image
    ExpenseIcon.Work -> Icons.Outlined.Work
    ExpenseIcon.Gift -> Icons.Outlined.CardGiftcard
    ExpenseIcon.Pets -> Icons.Outlined.Pets
    ExpenseIcon.Lifestyle -> Icons.Outlined.Spa
    ExpenseIcon.Swap -> Icons.Outlined.SwapHoriz
}

/** Show an icon inside a coloured badge. */
@Composable
internal fun IconBadge(
    icon: ExpenseIcon,
    background: Color,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    size: Dp = 44.dp,
    iconSize: Dp = (size * 0.55f).coerceIn(20.dp, 24.dp)
) {
    val colors = MaterialTheme.colorScheme
    val fill = com.example.myexpenseapp.ui.components.opaqueControlColour(background,colors.surface)
    Box(
        modifier = Modifier.size(size).background(fill, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        ExpenseIcon(
            icon = icon,
            modifier = Modifier.size(iconSize),
            tint = readableIconColour(tint,fill,colors.onSurface)
        )
    }
}

/** Show an icon with its unread count. */
@Composable
internal fun NotificationIconBadge(type: String, size: Dp = 42.dp) {
    val icon = when (type) {
        "BILL_REMINDER" -> ExpenseIcon.Bills
        "BUDGET_REACHED" -> ExpenseIcon.Calendar
        "SAVINGS_GOAL_REACHED" -> ExpenseIcon.Savings
        else -> ExpenseIcon.Notification
    }
    val tint = when (type) {
        "BILL_REMINDER" -> MaterialTheme.colorScheme.tertiary
        "BUDGET_REACHED" -> MaterialTheme.colorScheme.primary
        "SAVINGS_GOAL_REACHED" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }
    IconBadge(
        icon = icon,
        background = tint.copy(alpha = 0.14f),
        tint = tint,
        size = size
    )
}

/** Show content inside a styled app card. */
@Composable
internal fun ExpenseCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    color: Color = MaterialTheme.colorScheme.surface,
    brush: Brush? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier.mooOnLift(22f)
            .then(if (brush == null) Modifier else Modifier.background(brush, shape)),
        shape = shape,
        color = if (brush == null) color else Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = if (brush == null) androidx.compose.foundation.BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        content = content
    )
}

/** Show a section title and optional action. */
@Composable
internal fun SectionHeader(
    title: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    MooOnSectionHeader(title,action,onAction,modifier)
}



/** Show the app's main navigation tabs. */
@Composable
internal fun ExpenseBottomBar(
    items: List<ExpenseNavItem>,
    selectedIndex: Int,
    onItemClick: (Int) -> Unit,
    onCenterClick: () -> Unit,
    onQrScanClick: () -> Unit = {},
    onReceiptCodeScanClick: (() -> Unit)? = null,
    centerLabel: String = "Scan"
) {
    if (LocalNavigationManaged.current) return
    var quickActionsExpanded by rememberSaveable { mutableStateOf(value = false) }
    BackHandler(enabled = quickActionsExpanded) { quickActionsExpanded = false }

    FloatingNavigation(items, selectedIndex, onItemClick = {
        quickActionsExpanded = false
        onItemClick(it)
    }, actionLabel = if (quickActionsExpanded) tr("Close quick actions", "关闭快捷操作")
        else if (centerLabel == "Scan") tr("Open quick actions", "打开快捷操作") else centerLabel,
        expanded = quickActionsExpanded, onCenterClick = { quickActionsExpanded = !quickActionsExpanded },
        centerText = if (centerLabel == "Scan") tr("Scan", "扫码") else centerLabel) {
        QuickScanActions(
            onScanReceipt = { quickActionsExpanded = false; onCenterClick() },
            onScanQr = { quickActionsExpanded = false; (onReceiptCodeScanClick ?: onQrScanClick)() }
        )
    }
}

@Composable
private fun QuickScanActions(
    onScanReceipt: () -> Unit,
    onScanQr: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Quick Actions", "快捷操作"),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = tr("Choose an action", "选择操作"),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickScanAction(
                    icon = ExpenseIcon.Receipt,
                    title = tr("Scan Receipt", "扫描小票"),
                    subtitle = tr("Auto scan", "自动扫描"),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = onScanReceipt
                )
                QuickScanAction(
                    icon = ExpenseIcon.QrCode,
                    title = tr("QR / Barcode", "二维码 / 条码"),
                    subtitle = tr("Receipts & friends", "小票与好友"),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = onScanQr
                )
            }
        }
    }
}

@Composable
private fun QuickScanAction(
    icon: ExpenseIcon,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 104.dp).semantics { role = Role.Button },
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceVariant,
        contentColor = colors.onSurface
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            ExpenseIcon(icon = icon, modifier = Modifier.size(24.dp), tint = colors.primary)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Show the page title and back button. */
@Composable
internal fun ScreenHeader(
    title: String,
    subtitle: String,
    icon: ExpenseIcon,
    modifier: Modifier = Modifier,
    actionIcon: ExpenseIcon? = null,
    hasNotification: Boolean = false,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (actionIcon != null) {
            Box {
                Surface(
                    modifier = Modifier.size(48.dp).clickable { onAction?.invoke() },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        ExpenseIcon(actionIcon, Modifier.size(20.dp), MaterialTheme.colorScheme.onSurface)
                    }
                }
                if (hasNotification) {
                    SocialUnreadDot(
                        tr("Unread activity", "有未读内容"),
                        Modifier.align(Alignment.TopEnd),
                        count = 1
                    )
                }
            }
        }
    }
}

/** Show a small financial label and icon. */
@Composable
internal fun MetricChip(
    text: String,
    icon: ExpenseIcon,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ExpenseIcon(icon = icon, modifier = Modifier.size(14.dp), tint = tint)
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tint
        )
    }
}



/** Explain that this list has no records yet. */
@Composable
internal fun EmptyState(
    icon: ExpenseIcon,
    title: String,
    body: String,
    modifier: Modifier = Modifier
) {
    ExpenseCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(
                icon = icon,
                background = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                tint = MaterialTheme.colorScheme.primary,
                size = 58.dp
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}



/** Show the button for returning to the previous screen. */
@Composable
internal fun BackButton(onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .size(48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(contentAlignment = Alignment.Center) {
            ExpenseIcon(icon = ExpenseIcon.ArrowBack, modifier = Modifier.size(21.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}



/** Show the label above a form field. */
@Composable
internal fun FormLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

/** Show category amounts as a bar chart. */
@Composable
internal fun CategoryBars(
    labels: List<String>,
    sections: List<Pair<Float, Color>>,
    selectedIndex: Int,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        labels.forEachIndexed { index, label ->
            val (fraction, color) = sections[index]
            val barProgress = remember(index) { Animatable(0f) }
            LaunchedEffect(fraction, index) {
                barProgress.snapTo(0f)
                delay(index * 110L)
                barProgress.animateTo(
                    targetValue = fraction.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 650)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = if (selectedIndex == index) com.example.myexpenseapp.ui.components.opaqueControlColour(color.copy(alpha = 0.10f),MaterialTheme.colorScheme.surface) else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onItemClick(index) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(Modifier.size(9.dp).background(color, CircleShape))
                Text(
                    text = label,
                    modifier = Modifier.width(82.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (selectedIndex == index) FontWeight.Medium else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(barProgress.value)
                            .fillMaxSize()
                            .background(color, CircleShape)
                    )
                }
                Text(
                    text = "${(fraction * 100).toInt()}%",
                    modifier = Modifier.width(38.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (selectedIndex == index) color else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}



/** Show category shares as a donut chart. */
// Clean ring chart; keep category labels in the card's separate legend.
@Composable
internal fun DonutChart(
    sections: List<Pair<Float, Color>>,
    labels: List<String>? = null,
    centerText: String,
    selectedIndex: Int = -1,
    onSectionClick: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val revealProgress = remember(sections) { Animatable(0f) }
    LaunchedEffect(sections) {
        revealProgress.snapTo(0f)
        revealProgress.animateTo(1f, animationSpec = tween(durationMillis = 900))
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(sections, labels) {
                    detectTapGestures { tap ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dx = tap.x - center.x
                        val dy = tap.y - center.y
                        val radius = kotlin.math.sqrt(dx * dx + dy * dy)
                        val strokeWidth = 30.dp.toPx()
                        val chartRadius = minOf(size.width, size.height) / 2f
                        val outerRadius = chartRadius - strokeWidth * 0.35f
                        val innerRadius = outerRadius - strokeWidth * 1.65f
                        if (radius in innerRadius..outerRadius && sections.isNotEmpty()) {
                            val angle = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f + 360f) % 360f)
                            var accumulated = 0f
                            val hitIndex = sections.indexOfFirst { (fraction, _) ->
                                val end = accumulated + fraction.coerceAtLeast(0f) * 360f
                                val containsTap = angle >= accumulated && angle < end
                                accumulated = end
                                containsTap
                            }
                            if (hitIndex >= 0 && (labels == null || hitIndex < labels.size)) {
                                onSectionClick?.invoke(hitIndex)
                            }
                        }
                    }
                }
        ) {
            val strokeWidth = 30.dp.toPx()
            val diameter = minOf(size.width, size.height) - strokeWidth * 1.5f
            val arcBounds = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            var startAngle = -90f
            sections.forEachIndexed { index, (fraction, color) ->
                val sweep = (fraction.coerceAtLeast(0f) * 360f * revealProgress.value).coerceAtMost(360f)
                drawArc(
                    color = color,
                    startAngle = startAngle + 2f,
                    sweepAngle = (sweep - 4f).coerceAtLeast(0f),
                    useCenter = false,
                    topLeft = arcBounds,
                    size = Size(diameter, diameter),
                    style = Stroke(width = if (selectedIndex == index) strokeWidth + 3.dp.toPx() else strokeWidth, cap = StrokeCap.Round)
                )
                startAngle += sweep
            }
        }
        val selectedLabel = labels?.getOrNull(selectedIndex)
        val selectedPercent = sections.getOrNull(selectedIndex)?.first?.let { (it * 100).toInt() }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = centerText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (selectedLabel != null && selectedPercent != null) {
                val selectedColor = sections[selectedIndex].second
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.size(7.dp).background(selectedColor, CircleShape))
                        Text(
                            text = "$selectedLabel  $selectedPercent%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}



/** Draw a smooth line through the chart values. */
// Smooth Line Chart Composable for Home Screen Card and Reports Screen
@Composable
internal fun SmoothLineChart(
    points: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = Color.White,
    showTooltip: Boolean = false,
    tooltipLabel: String = "",
    selectedPointIndex: Int = -1,
    onPointSelected: ((Int) -> Unit)? = null
) {
    val revealProgress = remember(points) { Animatable(0f) }
    LaunchedEffect(points) {
        revealProgress.snapTo(0f)
        revealProgress.animateTo(1f, animationSpec = tween(durationMillis = 900))
    }
    Canvas(
        modifier = modifier.pointerInput(points) {
            detectTapGestures { tap ->
                if (points.size >= 2 && size.width > 0f) {
                    val nearestIndex = ((tap.x / size.width) * (points.size - 1))
                        .toInt()
                        .coerceIn(points.indices)
                    onPointSelected?.invoke(nearestIndex)
                }
            }
        }
    ) {
        if (points.size < 2) return@Canvas
        val width = size.width
        val height = size.height

        val max = points.maxOrNull() ?: 1f
        val min = points.minOrNull() ?: 0f
        val range = (max - min).coerceAtLeast(1f)

        val coordinates = points.mapIndexed { index, value ->
            val x = (index.toFloat() / (points.size - 1)) * width
            val y = height - ((value - min) / range) * (height * 0.7f * revealProgress.value) - (height * 0.15f)
            Offset(x, y)
        }

        val strokePath = Path().apply {
            moveTo(coordinates.first().x, coordinates.first().y)
            for (i in 0 until coordinates.size - 1) {
                val p1 = coordinates[i]
                val p2 = coordinates[i + 1]
                val controlPoint1 = Offset(p1.x + (p2.x - p1.x) / 2, p1.y)
                val controlPoint2 = Offset(p1.x + (p2.x - p1.x) / 2, p2.y)
                cubicTo(controlPoint1.x, controlPoint1.y, controlPoint2.x, controlPoint2.y, p2.x, p2.y)
            }
        }

        val fillPath = Path().apply {
            addPath(strokePath)
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.25f), lineColor.copy(alpha = 0.0f))
            )
        )

        drawPath(
            path = strokePath,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        coordinates.forEachIndexed { idx, point ->
            val isHighlighted = if (selectedPointIndex >= 0) {
                idx == selectedPointIndex
            } else {
                showTooltip && idx == points.lastIndex
            }
            drawCircle(
                color = lineColor,
                radius = if (isHighlighted) 7.dp.toPx() else 3.dp.toPx(),
                center = point
            )
            drawCircle(
                color = if (lineColor == Color.White) ExpensePurple else Color.White,
                radius = if (isHighlighted) 3.dp.toPx() else 1.5.dp.toPx(),
                center = point
            )
        }
    }
}

/** Let the user swipe a list item to delete it. */
@Composable
internal fun SwipeToDeleteItem(
    itemKey: Any,
    onDelete: () -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    var offsetX by remember(itemKey) { mutableStateOf(0f) }
    val remove by androidx.compose.runtime.rememberUpdatedState(onDelete)
    val density = LocalDensity.current
    val deleteThreshold = with(density) { 88.dp.toPx() }
    val revealWidth = with(density) { 116.dp.toPx() }

    Box(modifier = Modifier.fillMaxWidth()) {
        if (offsetX != 0f) Row(
            modifier = Modifier
                .matchParentSize()
                .background(ExpenseRed, RoundedCornerShape(14.dp))
                .padding(horizontal = 18.dp),
            horizontalArrangement = if (offsetX < 0f) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(tr("Delete", "删除"), color = Color.White, fontWeight = FontWeight.Medium)
        }
        content(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                .pointerInput(itemKey, deleteThreshold, revealWidth) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount).coerceIn(-revealWidth, revealWidth)
                        },
                        onDragCancel = { offsetX = 0f },
                        onDragEnd = {
                            val shouldDelete = kotlin.math.abs(offsetX) >= deleteThreshold
                            offsetX = 0f
                            if (shouldDelete) remove()
                        }
                    )
                }
        )
    }
}
