package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.OutlinedTextField

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.AppDialog
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.ui.components.MooOnDialogActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Confirm account deletion with the user's email. */
@Composable
internal fun DeleteAccountDialog(user: AppUser,onDismiss: ()->Unit,onDeleted: ()->Unit,
    onDelete: suspend (String)->Unit) {
    var email by remember {mutableStateOf("")}
    var understood by remember {mutableStateOf(false)}
    var busy by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf<String?>(null)}
    val scope=rememberCoroutineScope()
    AppDialog(onDismissRequest={if(!busy)onDismiss()}) {
        MooOnDialogFrame(
            title={Text(tr("Delete account","删除账号"),Modifier.testTag("delete-account-title"),fontWeight=FontWeight.ExtraBold)},
            onClose=onDismiss,closeEnabled=!busy,closeTag="delete-account-close",
            icon={Icon(Icons.Outlined.DeleteOutline,null,Modifier.size(22.dp),tint=MaterialTheme.colorScheme.error)},
            actions={MooOnDialogActions(primary={
                Button(enabled=!busy && understood && email.trim().equals(user.email,ignoreCase=true),
                    colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error,
                        contentColor=MaterialTheme.colorScheme.onError),shape=RoundedCornerShape(24.dp),
                    modifier=Modifier.heightIn(min=44.dp).testTag("delete-account-confirm"),onClick={
                        busy=true;error=null
                        scope.launch {
                            try {onDelete(email.trim());onDeleted()}
                            catch(cancelled:CancellationException) {throw cancelled}
                            catch(failure:Exception) {error=accountDeletionErrorMessage(failure, AppSettings.currentLanguage)}
                            finally {busy=false}
                        }
                    }) {Text(if(busy)tr("Deleting…","删除中…") else tr("Delete","删除"))}
            },secondary={
                OutlinedButton(enabled=!busy,onClick=onDismiss,modifier=Modifier.heightIn(min=44.dp),
                    shape=RoundedCornerShape(24.dp)) {Text(tr("Cancel","取消"))}
            })}
        ) {
            Text(tr("Your account and data will be deleted permanently. Groups you created and their shared bills will be deleted for all members.",
                "账号及个人资料将永久删除。你创建的群组及其账单也会为所有成员删除。"),style=MaterialTheme.typography.bodySmall)
            Text(tr("Other members’ personal records stay.","其他人的个人记录会保留。"),
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(email,{email=it;error=null},label={Text(tr("Account email","账号邮箱"))},
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),singleLine=true,enabled=!busy,
                modifier=Modifier.fillMaxWidth().testTag("delete-account-email"))
            Row(Modifier.fillMaxWidth().testTag("delete-account-understood")
                .toggleable(understood,enabled=!busy,role=Role.Checkbox,onValueChange={understood=it}),
                verticalAlignment=Alignment.CenterVertically) {
                Checkbox(understood,onCheckedChange=null,enabled=!busy)
                Text(tr("I understand this cannot be undone.","我明白此操作无法撤销。"),
                    style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
            }
            if(busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(tr("Deleting your account…","正在删除账号…"),style=MaterialTheme.typography.bodySmall)
            }
            error?.let {Text(it,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall,
                modifier=Modifier.testTag("delete-account-error"))}
        }
    }
}
