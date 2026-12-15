package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.ui.components.OutlinedTextField

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.SocialPerson
import com.example.myexpenseapp.ui.components.rememberAppFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Show the form for adding a friend. */
@Composable
internal fun AddFriendScreen(
    busy: Boolean, onBack: () -> Unit, onScan: () -> Unit, onNotifications: () -> Unit,
    onRequest: (Long) -> Unit, search: suspend (String) -> List<SocialPerson>, refreshKey: Long = 0
) {
    HideFloatingNavigation()
    var query by remember { mutableStateOf("") }
    var people by remember { mutableStateOf(emptyList<SocialPerson>()) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    val searchLatest by rememberUpdatedState(search)
    val feedback = rememberAppFeedback()
    LaunchedEffect(query, refreshKey, retry) {
        if (query.isBlank()) { people = emptyList(); loading = false; failed = false; return@LaunchedEffect }
        people = emptyList(); loading = true; failed = false
        delay(350)
        try { people = searchLatest(query.trim()) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) { failed = true; feedback.error(failure.message ?: tr("Search unavailable. Please retry.", "暂时无法搜索，请重试。")) }
        finally { loading = false }
    }
    BackHandler(enabled = !busy, onBack = onBack)
    SocialPageSurface {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
            contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item { SocialFormHeader(tr("Add friend", "添加好友"), onBack, !busy) }
            item {
                OutlinedTextField(query, { query = it.take(50) }, singleLine = true,
                    placeholder = { Text(tr("Search by name", "按名字搜索")) }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().testTag("friend-name-search"))
            }
            item {
                Text(tr("Find people using their profile name.", "输入对方的个人资料名字来查找。"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (failed) item { OutlinedButton(onClick = { retry++ }) { Text(tr("Retry search", "重新搜索")) } }
            else if (!loading && query.isNotBlank() && people.isEmpty()) item {
                SocialEmptyState(tr("No matching people", "找不到符合的用户"), tr("Try another name.", "试试其他名字。"))
            }
            items(people, key = { it.id }) { person ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SocialAvatar(person.id, person.name, size = 42.dp)
                        Text(person.name, Modifier.weight(1f), fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        when (person.relationship) {
                            "friend" -> Text(tr("Friends", "已是好友"), style = MaterialTheme.typography.labelMedium, color = SocialOnline)
                            "outgoing" -> Text(tr("Requested", "已申请"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            "incoming" -> TextButton(onClick = onNotifications, enabled = !busy) { Text(tr("Respond", "处理申请")) }
                            else -> FilledTonalButton(colors=ButtonDefaults.filledTonalButtonColors(disabledContainerColor=MaterialTheme.colorScheme.surfaceVariant),onClick = { onRequest(person.id) }, enabled = !busy, modifier = Modifier.testTag("request-person-${person.id}")) {
                                Text(tr("Add", "添加"))
                            }
                        }
                    }
                }
            }
            item {
                OutlinedButton(onClick = onScan, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.QrCodeScanner, null, Modifier.size(18.dp))
                    Text(tr("Scan friend's QR", "扫描好友二维码"), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/** Show the form for creating a group. */
@Composable
internal fun CreateGroupScreen(
    friends: List<AppUser>, busy: Boolean, onBack: () -> Unit,
    onCreate: (String, Set<Long>, String) -> Unit
) {
    HideFloatingNavigation()
    var name by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var avatar by remember { mutableStateOf("👥") }
    val feedback = rememberAppFeedback()
    BackHandler(enabled = !busy, onBack = onBack)
    SocialPageSurface {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
            contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item { SocialFormHeader(tr("Create group", "创建群组"), onBack, !busy) }
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Surface(Modifier.size(76.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Box(contentAlignment = Alignment.Center) { Text(avatar, style = MaterialTheme.typography.headlineLarge) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("👥", "🏠", "✈️", "🍜", "🎉").forEach { emoji ->
                            Surface(onClick = { avatar = emoji }, enabled = !busy, shape = CircleShape,
                                color = if (avatar == emoji) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(44.dp)) { Box(contentAlignment = Alignment.Center) { Text(emoji) } }
                        }
                    }
                }
            }
            item {
                OutlinedTextField(name, { name = it.take(80) }, singleLine = true, enabled = !busy,
                    label = { Text(tr("Group name", "群组名称")) }, shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("group-name"))
            }
            item {
                Text(tr("Invite friends", "邀请好友"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(tr("They join after accepting your invitation.", "好友接受邀请后才会加入。"),
                    Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (friends.isEmpty()) item {
                Text(tr("You can invite friends after creating the group.", "可以先创建群组，之后再邀请好友。"), style = MaterialTheme.typography.bodySmall)
            }
            items(friends, key = { it.id }) { friend ->
                Row(Modifier.fillMaxWidth().clickable(enabled = !busy) {
                    selected = if (friend.id in selected) selected - friend.id else selected + friend.id
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SocialAvatar(friend.id, friend.name, size = 40.dp)
                    Text(friend.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Checkbox(friend.id in selected, enabled = !busy, onCheckedChange = {
                        selected = if (friend.id in selected) selected - friend.id else selected + friend.id
                    })
                }
            }
            item {
                Button(enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("save-group"), onClick = {
                    if (name.trim().length !in 2..80) feedback.error(tr("Use 2 to 80 characters for the group name.", "群组名称请使用 2 至 80 个字符。"))
                    else onCreate(name.trim(), selected, avatar)
                }) { Text(if (busy) tr("Creating…", "创建中…") else tr("Create group", "创建群组")) }
            }
        }
    }
}

@Composable
private fun SocialFormHeader(title: String, onBack: () -> Unit, enabled: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        BackButton(onClick = { if (enabled) onBack() })
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
    }
}
