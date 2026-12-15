package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.ExpandableSection

/** Choose the wallet for this transaction. */
@Composable
internal fun TransactionWalletPicker(userId:Long,wallets:List<Wallet>,selected:Wallet?,savingsTotal:Double,
    onSelected:(Wallet)->Unit,onAddCard:()->Unit) {
    ExpandableSection(tr("Wallet","钱包"),"transaction-wallet",
        subtitle=selected?.name ?: tr("Add a card to continue","请先添加卡片"),initiallyExpanded=wallets.isEmpty(),
        leading={ExpenseIcon(ExpenseIcon.Wallet,modifier=Modifier.size(22.dp))}) {
        if(wallets.isNotEmpty()) {
            WalletCardCarousel(userId,wallets,selected?.id,selected?.balance ?: 0.0,savingsTotal,0.0,
                onWalletSelected=onSelected,onAddExpense={},onCardSettings={},balanceOnly=true,
                modifier=Modifier.fillMaxWidth().testTag("transaction-wallet-cards"),onAddCard=onAddCard)
            if(wallets.size>1)Text(tr("Swipe to choose a card","左右滑动选择卡片"),
                Modifier.align(Alignment.CenterHorizontally),style=MaterialTheme.typography.bodySmall)
            Text(tr("Hold a card to add another","长按卡片可添加新卡"),style=MaterialTheme.typography.labelSmall)
        } else EmptyWalletCard(onAddCard)
    }
}

/** Choose the category for this transaction. */
@Composable
internal fun TransactionCategoryPicker(categories:List<Category>,selected:Category?,initiallyExpanded:Boolean=false,onSelected:(Category)->Unit) {
    ExpandableSection(tr("Category","分类"),"transaction-category",initiallyExpanded=initiallyExpanded,
        subtitle=selected?.let {translatedCategoryName(it.name)} ?: tr("Select category","选择分类"),
        leading={CategoryGlyph(selected?.icon ?: "category",Modifier.size(20.dp))}) {
        if(categories.isEmpty())Text(tr("No categories available.","暂无分类。"))
        val iconHeight=with(LocalDensity.current) {28.sp.toDp()}.coerceAtLeast(32.dp)
        val labelHeight=with(LocalDensity.current) {MaterialTheme.typography.labelMedium.lineHeight.toDp()}*2
        val tileHeight=(24.dp+iconHeight+8.dp+labelHeight).coerceAtLeast(96.dp)
        val columns=if(LocalDensity.current.fontScale>1.3f)2 else 3
        categories.chunked(columns).forEach {row->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                row.forEach {category->
                    val active=category.id==selected?.id
                    Surface(Modifier.weight(1f).height(tileHeight).testTag("transaction-category-"+category.id)
                        .semantics {this.selected=active}.clickable {onSelected(category)},
                        shape=MaterialTheme.shapes.medium,
                        border=BorderStroke(1.dp,if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        color=if(active)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
                        Column(Modifier.fillMaxSize().padding(horizontal=6.dp,vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterVertically)) {
                            Box(Modifier.fillMaxWidth().height(iconHeight),contentAlignment=Alignment.Center) {
                                CategoryGlyph(category.icon,Modifier.size(24.dp))
                            }
                            Text(translatedCategoryName(category.name),modifier=Modifier.height(labelHeight),style=MaterialTheme.typography.labelMedium,textAlign=TextAlign.Center,
                                minLines=2,maxLines=2,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
                repeat(columns-row.size) {Spacer(Modifier.weight(1f))}
            }
        }
    }
}
