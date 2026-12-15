package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.ui.components.OutlinedTextField

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.rememberAppFeedback

/** Enter the group's name and initial members. */
@Composable
internal fun GroupFormDialog(
    group: Group? = null, friends: List<AppUser> = emptyList(), busy: Boolean,
    onClose: () -> Unit, onSave: (String, Set<Long>) -> Unit
) {
    var name by rememberSaveable(group?.id) { mutableStateOf(group?.name.orEmpty()) }
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    val feedback = rememberAppFeedback()
    SocialActionDialog(
        title = if (group == null) tr("Create group", "创建群组") else tr("Rename group", "重命名群组"),
        subtitle = tr("Give your group a name everyone recognises.", "为群组取一个大家都认得的名字。"),
        icon = Icons.Outlined.Groups, busy = busy,
        confirmLabel = if (busy) tr("Saving…", "保存中…") else tr("Save", "保存"),
        confirmTag = "save-group", onDismiss = onClose, onConfirm = {
            if (name.trim().length !in 2..80) feedback.error(tr("Use 2 to 80 characters for the group name.", "群组名称请使用 2 至 80 个字符。"))
            else onSave(name.trim(), selected)
        }
    ) {
        Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(name, { name = it.take(80) }, enabled = !busy, singleLine = true,
                label = { Text(tr("Group name", "群组名称")) },
                leadingIcon={Icon(Icons.Outlined.Groups,null)}, shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("group-name"))
            if (group == null) {
                Text(tr("Invite friends", "邀请好友"), style = MaterialTheme.typography.titleSmall)
                friends.forEach { friend ->
                    FriendSelectionRow(friend, friend.id in selected, !busy) {
                        selected = if (friend.id in selected) selected - friend.id else selected + friend.id
                    }
                }
            }
        }
    }
}

/** Choose friends to invite to the group. */
@Composable
internal fun InviteFriendsDialog(friends: List<AppUser>, busy: Boolean, onClose: () -> Unit, onInvite: (Set<Long>) -> Unit) {
    var selected by remember { mutableStateOf(emptySet<Long>()) }
    val feedback = rememberAppFeedback()
    val available = friends.map { it.id }.toSet()
    val selectedIds = selected.intersect(available)
    SocialActionDialog(
        title = tr("Invite friends", "邀请好友"),
        subtitle = tr("Choose who to invite. They can join after accepting.", "选择要邀请的好友，对方接受后就会加入。"),
        icon = Icons.Outlined.PersonAddAlt, busy = busy, onDismiss = onClose,
        confirmLabel = if (busy) tr("Sending…", "发送中…") else if (selectedIds.isEmpty()) tr("Invite", "邀请")
            else tr("Invite (${selectedIds.size})", "邀请（${selectedIds.size}）"),
        confirmTag = "send-group-invites", onConfirm = {
            if (selectedIds.isEmpty()) feedback.error(tr("Select at least one friend.", "请至少选择一位好友。"))
            else onInvite(selectedIds)
        }
    ) {
        if (friends.isEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(tr("No friends to invite", "暂无可邀请的好友"), fontWeight = FontWeight.Medium)
                    Text(tr("Members and friends with pending invitations are already included.", "已加入的成员和已有邀请的好友不会重复显示。"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Your friends", "你的好友"), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tr("${selectedIds.size} selected", "已选 ${selectedIds.size} 位"), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp).testTag("invite-friends-list"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(friends, key = { it.id }) { friend ->
                    FriendSelectionRow(friend, friend.id in selectedIds, !busy) {
                        selected = if (friend.id in selectedIds) selectedIds - friend.id else selectedIds + friend.id
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendSelectionRow(friend: AppUser, selected: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp),
        color = if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor=if(selected)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .65f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))) {
        Row(Modifier.fillMaxWidth().testTag("invite-friend-${friend.id}")
            .toggleable(selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() }).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SocialAvatar(friend.id, friend.name, size = 42.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(friend.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (selected) tr("Selected", "已选择") else tr("Friend", "好友"),
                    style = MaterialTheme.typography.bodySmall, color = if(selected)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Checkbox(selected, onCheckedChange = null, enabled = enabled, modifier = Modifier.size(24.dp))
        }
    }
}

/** Choose the group's avatar. */
@Composable
internal fun GroupAvatarDialog(
    group: Group, busy: Boolean, onClose: () -> Unit, onGallery: () -> Unit,
    onPreset: (String) -> Unit, onRemove: () -> Unit
) {
    SocialActionDialog(
        title = tr("Group photo", "群组头像"), subtitle = tr("Choose a photo or a group icon.", "选择照片，或挑选一个群组图案。"),
        icon = Icons.Outlined.PhotoCamera, busy = busy, confirmLabel = tr("Done", "完成"),
        onConfirm = onClose, onDismiss = onClose, showCancel = false
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = 330.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SocialAvatar(group.id, group.name, group = true, size = 76.dp)
            OutlinedButton(onClick = onGallery, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp))
                Text(tr("Choose photo", "选择照片"), Modifier.padding(start = 8.dp))
            }
            AppSettings.PRESET_AVATARS.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { emoji ->
                        Surface(onClick = { onPreset(emoji) }, enabled = !busy, modifier = Modifier.size(46.dp),
                            shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                            Box(contentAlignment = Alignment.Center) { Text(emoji, style = MaterialTheme.typography.titleLarge) }
                        }
                    }
                }
            }
            TextButton(onClick = onRemove, enabled = !busy) {
                Text(tr("Remove photo", "移除头像"), color = SocialDestructive)
            }
        }
    }
}
