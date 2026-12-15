package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.MemberGroupCard
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.AppDialog
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.ui.components.MooOnDialogActions
import com.example.myexpenseapp.ui.components.MooOnDialogArt
import com.example.myexpenseapp.ui.components.MooOnActionLabel
import androidx.compose.ui.window.DialogProperties
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Choose who can see group card details. */
@Composable
internal fun GroupCardPrivacyDialog(card: MemberGroupCard,onDismiss: ()->Unit,
    onSave: suspend (Boolean,Boolean,Long,String)->Unit) {
    var money by rememberSaveable(card.userId) {mutableStateOf(card.hideMoney)}
    var information by rememberSaveable(card.userId) {mutableStateOf(card.hideInformation)}
    val revision=rememberSaveable(card.userId) {card.revision}
    val request=rememberSaveable(money,information) {UUID.randomUUID().toString()}
    var busy by remember {mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val feedback=rememberAppFeedback()
    AppDialog(onDismissRequest={if(!busy)onDismiss()},
        properties=DialogProperties(usePlatformDefaultWidth=false,dismissOnBackPress=!busy,dismissOnClickOutside=!busy)) {
        MooOnDialogFrame(title={Text(tr("Privacy settings","隐私设置"))},onClose=onDismiss,
            art=MooOnDialogArt.GROUP,closeEnabled=!busy,modifier=Modifier.testTag("group-card-privacy-dialog"),
            closeTag="group-card-privacy-close",actions={
                MooOnDialogActions(primary={
                    com.example.myexpenseapp.ui.components.Button(enabled=!busy,
                        modifier=Modifier.testTag("save-group-card-privacy"),onClick={scope.launch {
                            busy=true
                            try {onSave(money,information,revision,request);feedback.success(tr("Privacy saved","隐私设置已保存"))}
                            catch(cancelled: CancellationException) {throw cancelled}
                            catch(error: Exception) {feedback.error(error.message ?: tr("Could not save privacy settings.","无法保存隐私设置。"))}
                            finally {busy=false}
                        }}) {MooOnActionLabel(if(busy)tr("Saving…","保存中…") else tr("Save","保存"))}
                },secondary={
                    com.example.myexpenseapp.ui.components.OutlinedButton(enabled=!busy,onClick=onDismiss) {
                        MooOnActionLabel(tr("Cancel","取消"))
                    }
                })
            }) {
            Text(tr("Only your member card is affected. You can still see it in full. The group overview and other members' cards stay visible.",
                "仅影响你自己的成员卡片，你仍可查看完整资料。群组总览和其他成员的卡片会照常显示。"))
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Hide money","隐藏金额"))
                    Text(tr("Show **** on your card to others","其他人在你的卡片上看到 ****"),style=MaterialTheme.typography.bodySmall)
                }
                Switch(money,{money=it},enabled=!busy,modifier=Modifier.testTag("group-card-hide-money"))
            }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Hide information","隐藏资料"))
                    Text(tr("Your card's overview, expenses and activity","你的卡片概览、消费和活动记录"),style=MaterialTheme.typography.bodySmall)
                }
                Switch(information,{information=it},enabled=!busy,modifier=Modifier.testTag("group-card-hide-information"))
            }
        }
    }
}
