package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.TextButton

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.myexpenseapp.ui.components.mooOnBackground
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.repository.SplitSessionService
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.*

/** Show shared split sessions the user can open. */
@Composable
internal fun SplitSessionEntryCards(rows: List<SplitSessionListing>, failed: Boolean, onRetry: () -> Unit,
    onOpen: (SplitSessionKey) -> Unit, userId: Long = 0, onView: (SplitSessionKey) -> Unit = onOpen,
    onRemove: (SplitSessionKey) -> Unit = {}) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var returning by rememberSaveable { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    val threshold = with(LocalDensity.current) { 22.dp.toPx() }
    val now by rememberSplitClock(rows.firstOrNull()?.serverNow ?: 0)
    fun expired(row: SplitSessionListing) = row.ownerId!=userId && !row.inside && !row.ownConfirmed &&
        !row.allConfirmed && row.rejoinUntil?.let {it<=now}==true
    fun canEnter(row: SplitSessionListing): Boolean {
        val host=row.ownerId==userId
        return !row.inside && row.canJoin && (host && row.status=="open" || !row.ownConfirmed) &&
            (host || row.rejoinUntil?.let {it>now} ?: (!row.joined && row.status=="open"))
    }
    fun attention(row: SplitSessionListing) = !expired(row) && (row.unread ||
        row.ownerId!=userId && !row.ownConfirmed && !row.allConfirmed && canEnter(row))
    val hasAttention=rows.any(::attention)
    Surface(shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp,MaterialTheme.colorScheme.primary.copy(alpha = .32f)),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().animateContentSize().testTag("recent-split-panel")) {
        Column {
            Surface(onClick = { expanded = !expanded },color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().testTag("recent-split-toggle")
                    .draggable(orientation = Orientation.Vertical,state = rememberDraggableState { drag+=it },
                        onDragStarted = {drag=0f},onDragStopped = {
                            if(drag>threshold)expanded=true
                            if(drag < -threshold)expanded=false
                            drag=0f
                        })) {
                Column(Modifier.padding(horizontal = 16.dp,vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = RoundedCornerShape(13.dp),color = MaterialTheme.colorScheme.primaryContainer) {
                            Icon(Icons.Outlined.History,null,Modifier.padding(10.dp).size(22.dp),tint = MaterialTheme.colorScheme.primary)
                        }
                        Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("Recent split","最近分账"),Modifier.weight(1f,fill=false),fontWeight = FontWeight.SemiBold,
                                    maxLines=2,overflow=TextOverflow.Ellipsis)
                                if(hasAttention)SocialUnreadDot(tr("Unread split activity","分账有未读内容"),
                                    Modifier.testTag("recent-split-dot"),count=rows.count(::attention))
                            }
                            Text(if(expanded)tr("Your shared bills","你参与的分账") else tr("Pull down to view bills","下拉查看分账"),
                                style = MaterialTheme.typography.labelSmall,color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(shape = RoundedCornerShape(9.dp),color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(rows.size.toString(),Modifier.padding(horizontal = 9.dp,vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium,color = MaterialTheme.colorScheme.primary)
                        }
                        Icon(if(expanded)Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                            if(expanded)tr("Collapse recent splits","收起最近分账") else tr("Expand recent splits","展开最近分账"),
                            Modifier.size(20.dp),tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(Modifier.size(34.dp,4.dp).background(MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(2.dp)))
                }
            }
            if(expanded)Column(Modifier.padding(start = 12.dp,end = 12.dp,bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
                Surface(shape = RoundedCornerShape(12.dp),color = MaterialTheme.colorScheme.background) {
                    Row(Modifier.padding(4.dp),horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(false,true).forEach {back->
                            Surface(onClick = {returning=back},shape = RoundedCornerShape(9.dp),
                                color = if(returning==back)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                contentColor = if(returning==back)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f).testTag(if(back)"rejoin-split-open" else "join-split-open")) {
                                Row(Modifier.padding(10.dp),verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center) {
                                    Text(if(back)tr("Rejoin","重新进入") else tr("Join","加入"),style = MaterialTheme.typography.labelLarge)
                                    if(rows.any {attention(it) && it.joined==back}) {
                                        Spacer(Modifier.width(7.dp));SocialUnreadDot(tr("Unread split activity","分账有未读内容"),count=rows.count {attention(it) && it.joined==back})
                                    }
                                }
                            }
                        }
                    }
                }
                if(failed)TextButton(onClick=onRetry,modifier=Modifier.testTag("retry-split-sessions")) {
                    Text(tr("Could not load recent splits. Retry","无法加载最近分账，点击重试"))
                }
                val visible=rows.filter {it.allConfirmed || it.joined==returning || returning && it.ownerId==userId}
                Column(Modifier.fillMaxWidth().heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if(visible.isEmpty())Text(if(returning)tr("No splits to rejoin.","暂无可重新进入的分账。")
                        else tr("Invitations and Calls appear here.","收到邀请或 Call 后会显示在这里。"),
                        Modifier.padding(10.dp),style = MaterialTheme.typography.bodySmall,color = MaterialTheme.colorScheme.onSurfaceVariant)
                    visible.forEach {row->
                        val hostDraft=row.ownerId==userId && row.status=="open"
                        val permitted=canEnter(row)
                        val content: @Composable (Modifier)->Unit = {modifier->
                            Surface(shape = RoundedCornerShape(16.dp),color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),
                                modifier = modifier.testTag("recent-split-"+row.billId)) {
                                Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if(row.ownerId!=userId && permitted && row.rejoinUntil!=null)
                                        SplitCallWindow(if(row.joined)null else tr("Join window","加入倒数"),
                                            row.rejoinUntil,now,Modifier.fillMaxWidth().testTag("rejoin-countdown-"+row.billId))
                                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                        SocialAvatar(row.ownerId,row.ownerName,size=36.dp)
                                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                            Text(row.title,maxLines=2,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium)
                                            Text(row.ownerName,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if(attention(row))SocialUnreadDot(tr("Unread split activity","分账有未读内容"),
                                            Modifier.testTag("recent-split-dot-"+row.billId))
                                        SplitTypeBadge(row.groupId!=null)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if(row.allConfirmed) {
                                            Icon(Icons.Outlined.CheckCircle,tr("All payments confirmed","全部已确认付款"),
                                                Modifier.size(20.dp).testTag("split-complete-"+row.billId),tint=SocialOnline)
                                            Text(tr("Completed","已完成"),Modifier.weight(1f),style=MaterialTheme.typography.labelMedium,color=SocialOnline)
                                        } else if(row.inside)Text(tr("In this split","已在分账中"),Modifier.weight(1f),
                                            style=MaterialTheme.typography.labelMedium,color=SocialOnline)
                                        else if((!row.ownConfirmed || hostDraft) && permitted)Button(onClick={onOpen(row.key)},
                                            modifier=Modifier.weight(1f).heightIn(min=40.dp).testTag("join-split-"+row.billId),
                                            shape=RoundedCornerShape(10.dp)) {
                                            Text(if(row.joined || row.ownerId==userId)tr("Rejoin","重新进入") else tr("Join","加入"))
                                        }
                                        else if(expired(row))Button(onClick={},enabled=false,
                                            modifier=Modifier.weight(1f).heightIn(min=40.dp).testTag("expired-split-"+row.billId),
                                            shape=RoundedCornerShape(10.dp),
                                            colors=ButtonDefaults.buttonColors(
                                                disabledContainerColor=MaterialTheme.colorScheme.surfaceVariant,
                                                disabledContentColor=MaterialTheme.colorScheme.onSurfaceVariant)) {
                                            Text(tr("Expired","已过期"))
                                        }
                                        else Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        key(row.ownerId,row.billId) {
                            RecordActions(row.title, if (row.allConfirmed) listOf(
                                RecordAction(tr("Delete", "删除"), ExpenseIcon.Delete, true,
                                    tr("Remove this completed split from your list?", "从你的列表中移除这笔已完成的分账？")) { onRemove(row.key) }
                            ) else emptyList(), onOpen = { onView(row.key) }, openLabel = tr("View bill", "查看账单"),
                                tag = "view-recent-split-" + row.billId,
                                onSwipeDelete = if (row.allConfirmed) ({ onRemove(row.key) }) else null, content = content)
                        }
                    }
                }
            }
        }
    }
}

/** Join and open the selected split session. */
@Composable
internal fun SplitSessionJoinRoute(user: AppUser, key: SplitSessionKey, api: SplitSessionService,
    onBack: () -> Unit, onSaved: (Long?) -> Unit, options: SplitBillOptions? = null,
    invitationService: com.example.myexpenseapp.data.repository.SplitInvitationService? = null,
    personDebtService: com.example.myexpenseapp.data.repository.PersonDebtService? = null) {
    val state = rememberRemoteContentState(key)
    var session by remember(key) { mutableStateOf<SplitSession?>(null) }
    RemoteLoadEffect(state) { state.load(fetch = { api.join(key) }, publish = { session = it }) }
    RemoteContent(state, onBack = onBack) {
        session?.let { joined ->
            androidx.compose.runtime.key(joined.ownerId, joined.billId) {
                SplitBillScreen(user, onBack = onBack, onSaved = onSaved, initialSession = joined,
                    sessionService = api, initialOptions = options, invitationService = invitationService,personDebtService=personDebtService)
            }
        }
    }
}

/** Open the selected shared split session. */
@Composable
internal fun SplitSessionViewRoute(user: AppUser, key: SplitSessionKey, api: SplitSessionService, onBack: () -> Unit) {
    val state = rememberRemoteContentState(key)
    var session by remember(key) { mutableStateOf<SplitSession?>(null) }
    RemoteLoadEffect(state) { state.load(fetch = { api.read(key) }, publish = { session = it }) }
    Surface(Modifier.fillMaxSize().mooOnBackground(), color = androidx.compose.ui.graphics.Color.Transparent) {
        RemoteContent(state, onBack = onBack) {
            session?.let {
                if (it.status == "saved") SavedSplitBillDialog(it.document, user.id, onBack, groupExpenseId = it.groupExpenseId)
                else SplitBillSummaryDialog(it.document, user.id, onBack, readOnly = true, paymentOnSave = true)
            }
        }
    }
}
