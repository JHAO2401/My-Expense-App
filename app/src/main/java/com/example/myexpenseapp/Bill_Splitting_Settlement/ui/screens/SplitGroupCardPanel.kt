package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.TextButton

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.GroupCardState
import com.example.myexpenseapp.data.preferences.tr

/** Choose a group card for this split. */
@Composable
internal fun SplitGroupCardPanel(userId: Long,state: GroupCardState?,loading: Boolean,onAddCard: ()->Unit,onRetry: ()->Unit) {
    val card=state?.cards?.firstOrNull {it.userId==userId}
    val title=card?.name ?: if(state!=null && !loading)tr("Add group card","添加群组卡片") else tr("Your group card","你的群组卡")
    PaymentCardDrawer("group:$userId",title,"split-group-card-panel","split-group-card-toggle",
        Modifier.padding(horizontal=20.dp)) {
        Column(Modifier.padding(start=10.dp,end=10.dp,bottom=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if(card!=null && !loading) {
                SplitPaymentCardFace(card.name,card.color,
                    groupCardAmount(card.budgetCents-(state.expenseCents[userId.toString()] ?: 0)),true,
                    modifier=Modifier.testTag("split-owned-group-card"),mediaPath=card.mediaPath,mediaMime=card.mediaMimeType,ownerCard=state.ownerId==userId)
            } else if(loading)Text(tr("Loading group card…","正在读取群组卡…"),Modifier.padding(4.dp),style=MaterialTheme.typography.bodySmall)
            else if(state==null)TextButton(onClick=onRetry) {Text(tr("Could not load group card. Retry","无法读取群组卡，点击重试"))}
            else Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(tr("Create your group card to record this bill.","先设置自己的群组卡，再记录这笔分账。"),
                    Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                CreateActionButton(tr("Add card","添加卡片"),
                    onAddCard,tag="split-group-card-add")
            }
        }
    }
}
