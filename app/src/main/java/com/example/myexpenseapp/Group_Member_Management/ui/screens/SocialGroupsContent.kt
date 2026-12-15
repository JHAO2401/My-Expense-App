package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.IconButton
import com.example.myexpenseapp.ui.components.OutlinedTextField

import com.example.myexpenseapp.ui.components.mooOnBackground

import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import com.example.myexpenseapp.ui.components.mooOnLift
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.WalletCardMedia

/** Check whether a person matches the search. */
internal fun matchesSocialSearch(query: String, vararg values: String): Boolean =
    query.trim().let { term -> term.isEmpty() || values.any { it.contains(term, ignoreCase = true) } }

internal val SocialOnline: Color
    @Composable get() = MaterialTheme.colorScheme.tertiary
internal val SocialOffline: Color
    @Composable get() = MaterialTheme.colorScheme.error

/** Show whether a friend is currently online. */
@Composable
internal fun SocialPresenceDot(online: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.size(11.dp).clip(CircleShape)
        .background(if (online) SocialOnline else SocialOffline)
        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
        .semantics { contentDescription = if (online) tr("Online", "在线") else tr("Offline", "离线") })
}

/** Show the number of unread social notices. */
@Composable
internal fun SocialUnreadDot(description: String,modifier: Modifier = Modifier,count: Int = 1) {
    if(count<=0)return
    Badge(modifier.semantics {contentDescription="$description: $count"},
        containerColor=MaterialTheme.colorScheme.error,contentColor=MaterialTheme.colorScheme.onError) {
        Text(if(count>99)"99+" else count.toString())
    }
}

/** Show searchable friends, groups, and invitations. */
@Composable
internal fun SocialGroupsContent(
    user: AppUser, groups: List<Group>, members: Map<Long, List<AppUser>>, friends: List<AppUser>,
    onlineFriends: Set<Long> = emptySet(), unreadChats: Map<Long, Int> = emptyMap(),
    onBack: () -> Unit = {}, onAddFriend: () -> Unit = {}, onCreateGroup: () -> Unit = {},
    onOpenGroup: (Group) -> Unit = {}, onChat: (AppUser) -> Unit = {},
    onNotifications: () -> Unit = {}, unreadNotifications: Int = 0, modifier: Modifier = Modifier,
    onGroupLongPress: (Group) -> Unit = {}, onFriendLongPress: (AppUser) -> Unit = {},
    unreadBillGroups: Set<Long> = emptySet(),groupNotices: Boolean = false,friendNotices: Boolean = false,
    unreadBillCounts: Map<Long,Int> = unreadBillGroups.associateWith {1},
    groupNoticeCount: Int = if(groupNotices)1 else 0,friendNoticeCount: Int = if(friendNotices)1 else 0
) {
    var query by rememberSaveable(user.id) { mutableStateOf("") }
    var tab by rememberSaveable(user.id) { mutableIntStateOf(0) }
    val tabOffset=remember {mutableFloatStateOf(0f)}
    val tabTranslation=Modifier.graphicsLayer {translationX=tabOffset.floatValue}
    var listTop by remember { mutableFloatStateOf(0f) }
    var tabsTop by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val visibleGroups = groups.filter { matchesSocialSearch(query, it.name) }
    val visibleFriends = friends.filter { matchesSocialSearch(query, it.name) }
    SocialPageSurface(modifier) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding()
            .boundedTabSwipe(query.isBlank(),tab,2,{tab=it},
                startAfterY=(tabsTop-listTop).coerceAtLeast(0f),contentOffset=tabOffset)
            .onGloballyPositioned {listTop=it.boundsInRoot().top}.testTag("social-list"),
            contentPadding = PaddingValues(20.dp,12.dp,20.dp,116.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackButton(onClick = onBack)
                    Text(tr("Groups", "群组"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                    BadgedBox(badge = { if (unreadNotifications > 0) SocialUnreadDot(
                        tr("Pending friend requests", "有待处理的好友申请"),Modifier.testTag("social-request-dot"),count=unreadNotifications) }) {
                        IconButton(onClick = onNotifications, modifier = Modifier.testTag("social-notifications")) {
                            Icon(Icons.Outlined.PersonAddAlt, tr("Friend requests", "好友申请"))
                        }
                    }
                }
            }
            item {
                OutlinedTextField(query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text(tr("Search friends or groups", "搜索好友或群组")) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, tr("Clear search", "清除搜索"))
                    } }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().testTag("social-search"))
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (tab == 0) tr("Your groups", "我的群组") else tr("Your friends", "我的好友"),
                        Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Button(onClick = if (tab == 0) onCreateGroup else onAddFriend,
                        shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag(if (tab == 0) "create-group" else "add-friend")) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(17.dp))
                        Text(if (tab == 0) tr("Create", "创建") else tr("Add friend", "添加好友"), Modifier.padding(start = 5.dp))
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().onGloballyPositioned {tabsTop=it.boundsInRoot().top}
                    .testTag("social-tabs"),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    listOf(tr("My Groups (${groups.size})", "群组（${groups.size}）"),
                        tr("Friends (${friends.size})", "好友（${friends.size}）")).forEachIndexed { index, label ->
                        Column(Modifier.clickable { tab = index }.testTag(if (index == 0) "groups-tab" else "friends-tab")
                            .padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(label, style = MaterialTheme.typography.labelLarge,
                                    color = if (tab == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                val count=if(index==0)groupNoticeCount+unreadBillCounts.values.sum()+unreadChats.filterKeys {it<0}.values.sum()
                                    else friendNoticeCount+unreadChats.filterKeys {it>0}.values.sum()
                                SocialUnreadDot(tr("Unread activity","有未读内容"),
                                    Modifier.testTag(if(index==0)"groups-tab-dot" else "friends-tab-dot"),count=count)
                            }
                            Box(Modifier.height(2.dp).width(if (index == 0) 110.dp else 96.dp)
                                .background(if (tab == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface))
                        }
                    }
                }
            }
            if (tab == 0 || query.isNotBlank()) {
                if (query.isNotBlank()) item { Text(tr("Groups", "群组"), style = MaterialTheme.typography.labelLarge) }
                item(key = "groups-card") {
                    if (visibleGroups.isEmpty()) SocialEmptyState(
                        if (query.isBlank()) tr("No groups yet", "暂无群组") else tr("No matching groups", "没有符合的群组"),
                        tr("Create a group and invite your friends.", "创建群组，再邀请好友加入。"),tabTranslation)
                    else Surface(tabTranslation.mooOnLift(20f),shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface,
                        border=BorderStroke(1.2.dp,MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(horizontal = 14.dp)) {
                            visibleGroups.forEachIndexed { index, group ->
                                val people = members[group.id].orEmpty()
                                val owner = if (group.createdBy == user.id) tr("You", "你")
                                    else people.firstOrNull { it.id == group.createdBy }?.name ?: tr("Owner", "群主")
                                Row(Modifier.fillMaxWidth().combinedClickable(onClick = { onOpenGroup(group) },
                                    onLongClickLabel = tr("Leave group", "退出群组"), onLongClick = { onGroupLongPress(group) })
                                    .testTag("group-${group.id}").padding(vertical = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SocialAvatar(group.id, group.name, group = true, size = 44.dp,
                                        modifier = Modifier.testTag("group-avatar-${group.id}"))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(group.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(tr("${people.size} ${if (people.size == 1) "member" else "members"} · Owner: $owner",
                                            "${people.size} 位成员 · 群主：$owner"),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if ((unreadChats[-group.id] ?: 0) > 0 || group.id in unreadBillGroups) {
                                        SocialUnreadDot(tr("Unread group activity", "群组有未读内容"),
                                            Modifier.testTag("group-unread-${group.id}"),count=(unreadChats[-group.id] ?: 0)+(unreadBillCounts[group.id] ?: 0))
                                    }
                                    Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (index < visibleGroups.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
                            }
                        }
                    }
                }
            }
            if (tab == 1 || query.isNotBlank()) {
                if (query.isNotBlank()) item { Text(tr("Friends", "好友"), style = MaterialTheme.typography.labelLarge) }
                item(key = "friends-card") {
                    if (visibleFriends.isEmpty()) SocialEmptyState(
                        if (query.isBlank()) tr("Your friends will appear here", "好友会显示在这里") else tr("No matching friends", "没有符合的好友"),
                        tr("Add a friend by name to start chatting.", "按名字添加好友，开始聊天。"),tabTranslation)
                    else Surface(tabTranslation.mooOnLift(20f),shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface,
                        border=BorderStroke(1.2.dp,MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(horizontal = 14.dp)) {
                            visibleFriends.forEachIndexed { index, friend ->
                                val online = friend.id in onlineFriends
                                Row(Modifier.fillMaxWidth().combinedClickable(onClick = { onChat(friend) },
                                    onLongClickLabel = tr("Remove friend", "删除好友"), onLongClick = { onFriendLongPress(friend) })
                                    .testTag("friend-${friend.id}").padding(vertical = 15.dp),
                                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box {
                                        SocialAvatar(friend.id, friend.name, size = 44.dp)
                                        SocialPresenceDot(online, Modifier.align(Alignment.BottomEnd))
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(friend.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (online) tr("Online", "在线") else tr("Offline", "离线"),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    val unread = unreadChats[friend.id] ?: 0
                                    SocialUnreadDot(tr("Unread messages","未读消息"),count=unread)
                                    Icon(Icons.Outlined.ChatBubbleOutline, tr("Chat with ${friend.name}", "与${friend.name}聊天"),
                                        Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (index < visibleFriends.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Provide the background for a social page. */
@Composable
internal fun SocialPageSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxSize().mooOnBackground(), color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) { content() }
}

@Composable
private fun SocialSectionTitle(title: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Explain that no friends or groups match this view. */
@Composable
internal fun SocialEmptyState(title: String, description: String, modifier: Modifier = Modifier) {
    Surface(modifier,shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Show a friend's or group's avatar. */
@Composable
internal fun SocialAvatar(id: Long, name: String, group: Boolean = false, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val tick = AppSettings.avatarChangeTick
    val path = remember(id, group, tick) {
        if (group) AppSettings.getGroupAvatarPath(context, id) else AppSettings.getUserAvatarPath(context, id)
    }
    val mime = remember(id, group, tick) {
        if (group) AppSettings.getGroupAvatarMimeType(context, id) else AppSettings.getUserAvatarMimeType(context, id)
    }
    val bitmap = remember(path, tick) { AppSettings.loadBitmap(path) }
    val preset = remember(id, group, tick) {
        if (group) AppSettings.getGroupAvatarPreset(context, id) else AppSettings.getUserAvatarPreset(context, id)
    }
    Box(modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        when {
            mime == "image/gif" && path != null -> WalletCardMedia(path, mime, Modifier.fillMaxSize())
            bitmap != null -> Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            !preset.isNullOrBlank() -> Text(preset, style = MaterialTheme.typography.titleLarge)
            else -> Text(name.take(1).uppercase().ifBlank { "?" }, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}
