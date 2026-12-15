package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.TextButton

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.chat.SocialRefreshBus
import com.example.myexpenseapp.data.entity.CycleType
import kotlinx.serialization.json.contentOrNull
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SwapHoriz
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.entity.NotificationChannel
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.remote.CloudMediaRepository
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.data.repository.SocialRepository
import com.example.myexpenseapp.ui.components.*
import kotlinx.coroutines.*

/** Show account notices and unread messages. */
@Composable
internal fun AccountNotificationsDialog(userId: Long, onClose: () -> Unit, onChanged: (List<UserNotification>) -> Unit = {},
    channel: NotificationChannel = NotificationChannel.GENERAL) {
    val context = LocalContext.current
    val repo = remember(context) { ExpenseRepository.getInstance(context) }
    val social = remember { SocialRepository() }
    val split = remember(context) { com.example.myexpenseapp.data.repository.SplitBillRepository(context) }
    var openedBill by remember { mutableStateOf<com.example.myexpenseapp.data.entity.SplitBillDocument?>(null) }
    val scope = rememberCoroutineScope()
    val feedback = rememberAppFeedback()
    val loadState = rememberRemoteContentState(userId)
    var notices by remember(userId) { mutableStateOf(emptyList<UserNotification>()) }
    var working by remember { mutableStateOf<Long?>(null) }
    var reminderCycles by remember(userId) {mutableStateOf(emptyMap<Long,CycleType>())}
    var actors by remember(userId) { mutableStateOf(emptyMap<Long, AppUser>()) }
    LaunchedEffect(userId, channel) {
        if (channel != NotificationChannel.SOCIAL) return@LaunchedEffect
        try { CloudMediaRepository.sync(context, userId) }
        catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
    }
    suspend fun reload() {
        loadState.load(fetch = {
            withContext(Dispatchers.IO) {
                if(channel==NotificationChannel.GENERAL)try {repo.checkFinanceAchievements()}
                catch(cancelled:CancellationException) {throw cancelled} catch(_:Exception) {}
                val result = repo.getUserNotifications(userId)
                if (result.any { channel.contains(it) && !it.isRead }) repo.markUserNotificationsRead(userId, channel)
                val people = if (channel == NotificationChannel.SOCIAL || result.any { channel.contains(it) && it.actorId != null })
                    repo.getVisibleUsers() else emptyList()
                val cycles=if(result.any {it.type=="BILL_REMINDER"})try {
                    repo.getBillsByUser(userId).associate {it.id to it.cycleType}
                } catch(cancelled:CancellationException) {throw cancelled} catch(_:Exception) {emptyMap()}
                else emptyMap()
                Triple(result.map {if(channel.contains(it))it.copy(isRead=true) else it},people.associateBy {it.id},cycles)
            }
        }, publish = { (items, people, cycles) -> notices = items; actors = people; reminderCycles=cycles; onChanged(items) })
    }
    RemoteLoadEffect(loadState) { reload() }
    AppAlertDialog(
        art=com.example.myexpenseapp.ui.components.MooOnDialogArt.NOTIFICATIONS,
        onDismissRequest = { if (working == null) onClose() },
        title = { Text(if (channel == NotificationChannel.SOCIAL) tr("Requests & invites", "申请与邀请") else tr("Notifications", "通知")) },
        text = {
            RemoteContent(loadState, compact = true) {
                val visible = notices.filter(channel::contains)
                if (visible.isEmpty()) Text(tr("You’re all caught up.", "目前没有新通知。"))
                else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(visible, key = { it.id }) { notice ->
                        val noticeActions = if (notice.status == "pending") emptyList() else listOf(
                            RecordAction(tr("Delete", "删除"), ExpenseIcon.Delete, true,
                                tr("Delete this notification?", "确定删除这条通知？")) {
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        if (notice.billId != null) split.dismissNotification(notice.id)
                                        else repo.deleteUserNotification(notice.id, userId)
                                    }
                                    notices = notices.filterNot { it.id == notice.id }
                                    onChanged(notices)
                                    feedback.success(tr("Notification deleted", "通知已删除"))
                                } catch (cancelled: CancellationException) { throw cancelled }
                                catch (_: Exception) { feedback.error(tr("Could not delete this notification.", "无法删除这条通知。")); reload() }
                            }
                            }
                        )
                        val content: @Composable (Modifier) -> Unit = { modifier ->
                            NotificationCardContent(notice, working == notice.id, modifier, actorName = actors[notice.actorId]?.name,
                                reminderCycle=(notice.financeDetail?.get("billId") as? JsonPrimitive)?.longOrNull?.let(reminderCycles::get), actions = noticeActions, onRespond = { accept ->
                                if (working == null) scope.launch {
                                    working = notice.id
                                    try {
                                        val result = withContext(Dispatchers.IO) {
                                            if (notice.type == "bill_invite") split.respondInvitation(notice.id, accept)
                                            else social.respond(notice.id, accept)
                                        }
                                        when (result) {
                                            "accepted" -> feedback.success(when (notice.type) {
                                                "friend_request" -> tr("Friend added", "好友已添加")
                                                "bill_invite" -> tr("Joined the split bill", "已加入分账")
                                                else -> tr("Joined the group", "已加入群组")
                                            })
                                            "declined" -> feedback.success(tr("Invitation declined", "已拒绝邀请"))
                                            else -> feedback.error(tr("This invitation is no longer available.", "这个邀请已经失效。"))
                                        }
                                        SocialRefreshBus.refresh()
                                        if(notice.type=="bill_invite" && result=="accepted" && notice.actorId!=null && notice.billId!=null) {
                                            com.example.myexpenseapp.data.entity.SplitSessionNavigation.open(userId,notice.actorId,notice.billId)
                                            onClose()
                                        } else reload()
                                    } catch (cancelled: CancellationException) { throw cancelled }
                                    catch (error: Exception) { feedback.error(error.message ?: tr("Could not respond. Please retry.", "暂时无法处理，请重试。")) }
                                    finally { working = null }
                                }
                            }, onJoinSplit = if(notice.billId!=null && notice.actorId!=null &&
                                (notice.type=="bill_reminder" || (notice.type=="bill_invite" && notice.status=="accepted"))) ({
                                    com.example.myexpenseapp.data.entity.SplitSessionNavigation.open(userId,notice.actorId,notice.billId)
                                    onClose()
                                }) else null,
                                onViewBill = if (notice.type == "bill_ready" && notice.billId != null && notice.actorId != null) ({
                                scope.launch {
                                    working = notice.id
                                    try { openedBill = split.sharedCustomBill(notice.billId, notice.actorId) }
                                    catch (cancelled: CancellationException) { throw cancelled }
                                    catch (error: Exception) { feedback.error(error.message ?: tr("Could not open this bill.", "无法打开这张账单。")) }
                                    finally { working = null }
                                }
                            }) else null)
                        }
                        content(Modifier)
                    }
                }
            }
        },
        confirmButton = { com.example.myexpenseapp.ui.components.Button(onClick = onClose, enabled = working == null) { Text(tr("Done", "完成")) } }
    )
    openedBill?.let { document ->
        SavedSplitBillDialog(document, userId, onClose = { openedBill = null })
    }
}

/** Show the details and actions for one notice. */
@Composable
internal fun NotificationCardContent(
    notice: UserNotification,busy: Boolean=false,modifier: Modifier=Modifier,
    actorName: String?=null,onRespond: (Boolean)->Unit={},onViewBill: (()->Unit)?=null,
    onJoinSplit: (()->Unit)?=null,actions: List<RecordAction> = emptyList(),reminderCycle: CycleType?=null
) {
    val localized=com.example.myexpenseapp.data.entity.notificationCopy(notice,
        com.example.myexpenseapp.data.preferences.AppSettings.currentLanguage,actorName,reminderCycle)
    val request=notice.type in setOf("friend_request","group_invite","bill_invite")
    val accepted=notice.status=="accepted" || notice.type in setOf("friend_accepted","group_accepted")
    val handled=(request && notice.status!="pending") || accepted
    val finance=notice.type in setOf("BILL_REMINDER","BUDGET_REACHED","SAVINGS_GOAL_REACHED","WALLET_TRANSFER")
    val subject=if(notice.type=="BILL_REMINDER")
        ((notice.financeDetail?.get("billName") as? JsonPrimitive)?.contentOrNull ?: notice.title).takeIf {it.isNotBlank()}
        else null
    val message=if(subject==null)localized.message else localized.message.removePrefix(subject+"\n")
    val name=actorName ?: notice.message.substringBefore(" invited").substringBefore(" wants")
        .substringBefore(" accepted").substringBefore(" ").ifBlank {notice.title}
    val colours=MaterialTheme.colorScheme
    RecordActions(localized.title,actions,modifier,enabled=!busy,onOpen=onViewBill,
        openLabel=tr("View bill","查看账单"),tag="notification-"+notice.id,
        onSwipeDelete=if(notice.status!="pending")actions.firstOrNull {it.destructive}?.onSelect else null) {interaction->
        Surface(interaction.fillMaxWidth(),shape=RoundedCornerShape(20.dp),
            color=colours.surfaceVariant,contentColor=colours.onSurface,border=BorderStroke(1.dp,colours.outlineVariant)) {
            Row(Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.Top) {
                if(finance)Surface(Modifier.size(44.dp).testTag("notification-avatar-"+notice.id),
                    shape=RoundedCornerShape(14.dp),color=colours.surface,border=BorderStroke(1.dp,colours.outlineVariant)) {
                    Box(contentAlignment=Alignment.Center) {
                        Icon(when(notice.type) {
                            "WALLET_TRANSFER"->Icons.Outlined.SwapHoriz
                            "BILL_REMINDER"->Icons.Outlined.NotificationsActive
                            "BUDGET_REACHED"->Icons.Outlined.PieChart
                            else->Icons.Outlined.Savings
                        },null,Modifier.size(23.dp),tint=colours.primary)
                    }
                } else SocialAvatar(notice.actorId ?: 0,name,size=44.dp,modifier=Modifier.testTag("notification-avatar-"+notice.id))
                Column(Modifier.weight(1f)) {
                    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.Top) {
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                Text(localized.title.ifBlank {tr("Account update","账号通知")},
                                    Modifier.testTag("notification-title-"+notice.id),
                                    style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis)
                                subject?.let {Text(it,Modifier.testTag("notification-subject-"+notice.id),
                                    style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold)}
                            }
                            Column(Modifier.widthIn(max=86.dp),horizontalAlignment=Alignment.End,
                                verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                BasicText(AppSettings.formatDateTime(notice.createdAt,"d MMM")+"\n"+
                                    AppSettings.formatDateTime(notice.createdAt,"h:mm a"),
                                    Modifier.testTag("notification-time-"+notice.id),maxLines=2,softWrap=false,
                                    autoSize=TextAutoSize.StepBased(minFontSize=9.sp,maxFontSize=10.sp),
                                    style=MaterialTheme.typography.labelSmall.copy(color=colours.onSurfaceVariant,
                                        textAlign=androidx.compose.ui.text.style.TextAlign.End))
                                if(handled) {
                                    val tint=if(accepted)SocialOnline else colours.onSurfaceVariant
                                    Surface(shape=RoundedCornerShape(8.dp),color=colours.surface,
                                        border=BorderStroke(1.dp,tint),modifier=Modifier.testTag("notification-status-"+notice.id)) {
                                        Text(if(accepted)tr("Accepted","已接受") else when(notice.status) {
                                            "declined"->tr("Declined","已拒绝")
                                            "cancelled"->tr("Cancelled","已取消")
                                            else->tr("Expired","已失效")
                                        },Modifier.padding(horizontal=7.dp,vertical=5.dp),style=MaterialTheme.typography.labelSmall,color=tint)
                                    }
                                }
                            }
                        }
                        Text(message,Modifier.testTag("notification-message-"+notice.id),
                            style=MaterialTheme.typography.bodySmall,color=colours.onSurfaceVariant)
                    }
                    if(onJoinSplit!=null)TextButton(onClick=onJoinSplit,enabled=!busy,
                        modifier=Modifier.fillMaxWidth().padding(top=10.dp).testTag("join-notification-split-"+notice.id)) {
                        MooOnActionLabel(tr("Open split bill","进入分账"))
                    }
                    if(request && notice.status=="pending") {
                        val available=notice.actorId!=null && (notice.type=="friend_request" || notice.groupId!=null || (notice.type=="bill_invite" && notice.billId!=null))
                        Row(Modifier.fillMaxWidth().padding(top=10.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            com.example.myexpenseapp.ui.components.OutlinedButton(onClick={onRespond(false)},enabled=!busy,
                                contentPadding=PaddingValues(horizontal=10.dp),modifier=Modifier.weight(1f).testTag("decline-"+notice.id)) {
                                MooOnActionLabel(if(available)tr("Decline","拒绝") else tr("Dismiss","关闭"))
                            }
                            if(available)Button(onClick={onRespond(true)},enabled=!busy,contentPadding=PaddingValues(horizontal=10.dp),
                                modifier=Modifier.weight(1f).testTag("accept-"+notice.id)) {
                                MooOnActionLabel(if(busy)tr("Saving…","保存中…") else tr("Accept","接受"))
                            }
                        }
                    }
                }
            }
        }
    }
}