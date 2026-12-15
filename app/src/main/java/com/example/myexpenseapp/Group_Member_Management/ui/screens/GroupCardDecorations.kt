package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.GroupCardMediaRepository
import com.example.myexpenseapp.ui.components.WalletCardMedia
import kotlinx.coroutines.CancellationException

/** Show which member owns the group. */
@Composable
internal fun GroupOwnerCrown(modifier: Modifier = Modifier) {
    val description=tr("Group owner","群主")
    Canvas(modifier.size(18.dp).semantics {contentDescription=description}) {
        val w=size.width;val h=size.height
        val crown=Path().apply {
            moveTo(w*.14f,h*.72f);lineTo(w*.05f,h*.22f);lineTo(w*.31f,h*.4f)
            lineTo(w*.5f,h*.08f);lineTo(w*.69f,h*.4f);lineTo(w*.95f,h*.22f)
            lineTo(w*.86f,h*.72f);close()
        }
        drawPath(crown,Color(0xFFFFD36C))
        drawRoundRect(Color(0xFFFFD36C),Offset(w*.14f,h*.79f),Size(w*.72f,h*.12f))
    }
}
/** Draw the decorative group card artwork. */
@Composable
internal fun GroupCardArt(path: String?,mime: String?,modifier: Modifier,playbackEnabled: Boolean=true) {
    val context=LocalContext.current
    var local by remember(path) {mutableStateOf<String?>(null)}
    LaunchedEffect(path) {
        local=null
        if(path!=null)try {local=GroupCardMediaRepository.file(context,path).absolutePath}
        catch(cancelled: CancellationException) {throw cancelled}
        catch(_: Exception) {}
    }
    WalletCardMedia(local,mime,modifier,playbackEnabled)
}
