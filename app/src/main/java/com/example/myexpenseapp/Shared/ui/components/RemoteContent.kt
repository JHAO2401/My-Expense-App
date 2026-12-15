package com.example.myexpenseapp.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.screens.BackButton
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

/** Choose the placeholders shown while a screen loads. */
internal enum class SkeletonLayout { HOME, PROFILE, LIST, BILLS, REPORTS, FORM, DASHBOARD }

/** Replaces old data, including its click targets, until a complete fresh snapshot is ready. */
@Composable
internal fun RemoteContent(
    state: RemoteContentState,
    layout: SkeletonLayout = SkeletonLayout.LIST,
    additionalState: RemoteContentState? = null,
    waitForMedia: Boolean = false,
    compact: Boolean = false,
    onBack: (() -> Unit)? = null,
    loading: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val media = if (waitForMedia) LocalMediaContentState.current else null
    val states = listOfNotNull(state, additionalState, media)
    val savedContent = rememberSaveableStateHolder()
    ConnectionReloadEffect(states)
    when {
        states.any { it.phase == RemoteContentPhase.LOADING } ->
            if (loading != null) loading() else if (compact) RemoteLoadingRows() else RemoteLoadingSkeleton(layout = layout, onBack = onBack)
        states.any { it.phase == RemoteContentPhase.ERROR } -> {
            Column(
                if (compact) Modifier.fillMaxWidth().padding(12.dp)
                else Modifier.fillMaxSize().mooOnBackground()
                    .statusBarsPadding().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                onBack?.let { BackButton(onClick = it) }
                Text(tr("Could not load the latest content", "无法加载最新内容"), style = MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onBackground)
                Text(
                    tr("Check your connection and try again.", "请检查网络后重试。"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { states.forEach { it.retry() } }) { Text(tr("Retry", "重试")) }
            }
        }
        else -> savedContent.SaveableStateProvider("ready") { content() }
    }
}

/** Show placeholders while remote data loads. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun RemoteLoadingSkeleton(
    layout: SkeletonLayout=SkeletonLayout.HOME,onBack: (()->Unit)?=null,modifier: Modifier=Modifier
) {
    if(onBack!=null)androidx.activity.compose.BackHandler(onBack=onBack)
    val description=tr("Loading the latest content","正在加载最新内容")
    Box(modifier.fillMaxSize().mooOnBackground().statusBarsPadding()
        .semantics {contentDescription=description;liveRegion=LiveRegionMode.Polite},
        contentAlignment=Alignment.Center) {
        Column(Modifier.padding(24.dp).widthIn(max=320.dp),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            MooOnLoadingAnimation(Modifier.fillMaxWidth(.88f))
            Text(description,style=MaterialTheme.typography.bodyMedium,
                color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center)
        }
    }
}

/** Show a placeholder while a card loads. */
@Composable
internal fun RemoteCardSkeleton(height: Dp,avatar: Boolean=false) {
    Surface(shape=RoundedCornerShape(20.dp),color=MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(height).padding(12.dp),
            contentAlignment=Alignment.Center) {
            val width=minOf(if(avatar)180.dp else 224.dp,maxWidth,maxHeight*MOO_ON_LOADING_ASPECT)
            MooOnLoadingAnimation(Modifier.width(width.coerceAtLeast(1.dp)))
        }
    }
}

@Composable
private fun RemoteLoadingRows() {RemoteCardSkeleton(128.dp)}

@Preview(name = "Home shimmer · dark", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Home shimmer · light", widthDp = 320, heightDp = 700)
@Composable
private fun HomeShimmerPreview() {
    MyExpenseAppTheme { RemoteLoadingSkeleton(SkeletonLayout.HOME) }
}

@Preview(name = "Reports shimmer", widthDp = 360, heightDp = 760)
@Composable
private fun ReportsShimmerPreview() {
    MyExpenseAppTheme { RemoteLoadingSkeleton(SkeletonLayout.REPORTS) }
}
