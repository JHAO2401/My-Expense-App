package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.DeleteOutline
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
import com.example.myexpenseapp.data.entity.GroupRemovalCheck
import com.example.myexpenseapp.data.entity.groupSplitRemovalMessage
import com.example.myexpenseapp.data.entity.groupMemberBalanceMessage
import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.rememberAppFeedback

/** Confirm leaving the group or transferring ownership. */
@Composable
internal fun LeaveGroupDialog(
    user: AppUser, group: Group, members: List<AppUser>, busy: Boolean,
    onDismiss: () -> Unit, onLeave: (Long?, Boolean) -> Unit,
    splitCheck: GroupRemovalCheck = GroupRemovalCheck.READY, onRetry: () -> Unit = {}
) {
    val owner = group.createdBy == user.id
    val candidates = members.filter { it.id != user.id }.distinctBy { it.id }
    val deleting = owner && candidates.isEmpty()
    var successor by rememberSaveable(group.id) { mutableStateOf<Long?>(null) }
    val feedback = rememberAppFeedback()
    SocialActionDialog(
        title = if (deleting) tr("Delete & leave?", "删除并退出？") else tr("Leave group?", "退出群组？"),
        subtitle = when {
            deleting -> tr("You're the only member. Leaving deletes this group, its chat and shared bills.",
                "群里只有你一人。退出时会删除这个群组、群聊和群组账单。")
            owner -> tr("Choose a new owner before you leave. The group and its history will stay with the members.",
                "退出前请选择一位新群主，群组和历史记录会为其他成员保留。")
            else -> tr("You'll lose access to this group's chat and shared bills.", "退出后，你将无法再查看群聊和群组账单。")
        },
        icon = Icons.AutoMirrored.Outlined.Logout, destructive = true, busy = busy,
        confirmLabel = if (busy) tr("Leaving…", "退出中…") else if (deleting) tr("Delete & leave", "删除并退出") else tr("Leave group", "退出群组"),
        confirmTag = "confirm-leave-group", confirmEnabled = splitCheck == GroupRemovalCheck.READY,
        onDismiss = onDismiss, onConfirm = {
            if (splitCheck != GroupRemovalCheck.READY) return@SocialActionDialog
            if (owner && !deleting && candidates.none { it.id == successor })
                feedback.error(tr("Select a new owner first.", "请先选择新群主。"))
            else onLeave(if (owner && !deleting) successor else null, deleting)
        }
    ) {
        SocialIdentityCard(group.id, group.name, group = true)
        GroupRemovalStatus(splitCheck, onRetry)
        if (owner && !deleting && splitCheck == GroupRemovalCheck.READY) {
            Text(tr("New owner", "新群主"), Modifier.padding(top = 16.dp, bottom = 10.dp),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(candidates, key = { it.id }) { member ->
                    val checked = successor == member.id
                    Surface(shape = RoundedCornerShape(14.dp),
                        color = if(checked)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor=if(checked)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary.copy(alpha = .6f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))) {
                        Row(Modifier.fillMaxWidth().testTag("next-owner-${member.id}")
                            .selectable(checked, enabled = !busy, role = Role.RadioButton, onClick = { successor = member.id }).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SocialAvatar(member.id, member.name, size = 36.dp)
                            Text(member.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            RadioButton(checked,onClick=null,enabled=!busy,modifier=Modifier.size(24.dp),
                                colors=RadioButtonDefaults.colors(selectedColor=MaterialTheme.colorScheme.onPrimary))
                        }
                    }
                }
            }
        }
    }
}

/** Confirm deletion of the selected group. */
@Composable
internal fun DeleteGroupDialog(
    group: Group, busy: Boolean, splitCheck: GroupRemovalCheck,
    onDismiss: () -> Unit, onDelete: () -> Unit, onRetry: () -> Unit = {}
) {
    SocialActionDialog(
        title = tr("Delete group?", "删除群组？"),
        subtitle = tr("This deletes the group, its chat and shared bills for everyone.", "这会为所有成员删除群组、聊天和群组账单。"),
        icon = Icons.Outlined.DeleteOutline,
        confirmLabel = tr("Delete", "删除"), destructive = true, busy = busy,
        confirmTag = "confirm-delete-group", confirmEnabled = splitCheck == GroupRemovalCheck.READY,
        onDismiss = onDismiss, onConfirm = { if (splitCheck == GroupRemovalCheck.READY) onDelete() }
    ) {
        SocialIdentityCard(group.id, group.name, group = true)
        GroupRemovalStatus(splitCheck, onRetry)
    }
}

@Composable
private fun GroupRemovalStatus(check: GroupRemovalCheck, onRetry: () -> Unit) {
    when (check) {
        GroupRemovalCheck.READY -> Unit
        GroupRemovalCheck.BLOCKED -> Text(groupSplitRemovalMessage(), Modifier.padding(top = 12.dp)
            .testTag("group-split-blocked"), fontWeight = FontWeight.SemiBold)
        GroupRemovalCheck.CHECKING -> Row(Modifier.padding(top = 12.dp).testTag("group-split-checking"),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(tr("Checking split bills…", "正在检查分账…"))
        }
        GroupRemovalCheck.FAILED -> Column(Modifier.padding(top = 12.dp).testTag("group-split-check-failed")) {
            Text(tr("Could not check the current split bills. Try again.", "未能检查当前分账，请重试。"))
            TextButton(onClick = onRetry, modifier = Modifier.testTag("retry-group-split-check")) {
                Text(tr("Retry", "重试"))
            }
        }
    }
}

/** Confirm removal of the selected group member. */
@Composable
internal fun RemoveGroupMemberDialog(
    member: AppUser, busy: Boolean, check: GroupRemovalCheck,
    onDismiss: () -> Unit, onRemove: () -> Unit, onRetry: () -> Unit = {}
) {
    SocialActionDialog(
        title = tr("Remove member?", "移除成员？"),
        subtitle = tr("They will lose access to this group's chat and shared bills.", "对方将无法再查看这个群组的聊天和账单。"),
        icon = Icons.Outlined.PersonRemove, confirmLabel = tr("Remove", "移除"),
        destructive = true, busy = busy, confirmTag = "confirm-remove-group-member",
        confirmEnabled = check == GroupRemovalCheck.READY,
        onDismiss = onDismiss, onConfirm = { if (check == GroupRemovalCheck.READY) onRemove() }
    ) {
        SocialIdentityCard(member.id, member.name)
        when (check) {
            GroupRemovalCheck.READY -> Unit
            GroupRemovalCheck.BLOCKED -> Text(groupMemberBalanceMessage(),
                Modifier.padding(top = 12.dp).testTag("member-balance-blocked"),
                fontWeight = FontWeight.SemiBold)
            GroupRemovalCheck.CHECKING -> Row(Modifier.padding(top = 12.dp).testTag("member-balance-checking"),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(tr("Checking group balance…", "正在检查群组余额…"))
            }
            GroupRemovalCheck.FAILED -> Column(Modifier.padding(top = 12.dp).testTag("member-balance-check-failed")) {
                Text(tr("Could not check this member's group balance. Try again.", "未能检查此成员的群组余额，请重试。"))
                TextButton(onClick = onRetry, modifier = Modifier.testTag("retry-member-balance-check")) {
                    Text(tr("Retry", "重试"))
                }
            }
        }
    }
}

/** Confirm removal of the selected friend. */
@Composable
internal fun RemoveFriendDialog(friend: AppUser, busy: Boolean, onDismiss: () -> Unit, onRemove: () -> Unit) {
    SocialActionDialog(
        title = tr("Remove friend?", "删除好友？"),
        subtitle = tr("This removes your friendship and your private chat history. You can still meet in shared groups.",
            "这会删除你们的好友关系和私聊记录。你们仍可出现在共同群组中。"),
        icon = Icons.Outlined.PersonRemove, destructive = true, busy = busy,
        confirmLabel = if (busy) tr("Removing…", "删除中…") else tr("Remove", "删除"),
        confirmTag = "confirm-remove-friend", onDismiss = onDismiss, onConfirm = onRemove
    ) {
        SocialIdentityCard(friend.id, friend.name)
    }
}

@Composable
private fun SocialIdentityCard(id: Long, name: String, group: Boolean = false) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SocialAvatar(id, name, group, size = 42.dp)
            Text(name, Modifier.weight(1f), fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
