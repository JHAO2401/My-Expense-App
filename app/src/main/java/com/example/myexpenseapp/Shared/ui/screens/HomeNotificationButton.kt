package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr

/** Open the account's notifications from the home screen. */
@Composable
internal fun HomeNotificationButton(count:Int,onClick:()->Unit) {
    // The badge is a sibling of the rounded surface, so its corners cannot clip it.
    Box(Modifier.size(48.dp).testTag("home-notifications"),contentAlignment=Alignment.Center) {
        Surface(Modifier.size(40.dp).clickable(onClick=onClick),shape=RoundedCornerShape(12.dp),
            color=MaterialTheme.colorScheme.surface,
            border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
            Box(contentAlignment=Alignment.Center) {
                Icon(Icons.Outlined.Notifications,tr("Notifications","通知"),Modifier.size(20.dp))
            }
        }
        if(count>0)SocialUnreadDot(tr("Notifications","通知"),
            Modifier.align(Alignment.TopEnd).testTag("home-notification-badge"),count=count)
    }
}
