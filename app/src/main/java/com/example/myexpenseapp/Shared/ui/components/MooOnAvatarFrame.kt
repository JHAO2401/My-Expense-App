package com.example.myexpenseapp.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette

/** Draw the frame around an account or group avatar. */
@Composable
internal fun MooOnAvatarFrame(onClick: ()->Unit,modifier: Modifier=Modifier,compact: Boolean=false,
    content: @Composable BoxScope.()->Unit) {
    val p=LocalMooOnPalette.current
    val prefix=if(compact)"home-avatar" else "profile-avatar"
    Box(modifier.size(if(compact)52.dp else 100.dp,if(compact)62.dp else 116.dp)
        .clickable(onClick=onClick).testTag("${prefix}-frame")) {
        Surface(Modifier.align(Alignment.BottomCenter).size(if(compact)48.dp else 88.dp)
            .testTag("${prefix}-ring").mooOnLift(if(compact)27f else 44f,p),
            shape=CircleShape,color=p.highlight,border=BorderStroke(if(compact)1.6.dp else 2.4.dp,p.line)) {
            Surface(Modifier.padding(if(compact)4.dp else 6.dp),shape=CircleShape,color=p.hero,
                border=BorderStroke(1.dp,p.line)) {
                Box(Modifier.fillMaxSize().padding(if(compact)2.dp else 3.dp).clip(CircleShape)
                    .testTag("${prefix}-content"),contentAlignment=Alignment.Center,content=content)
            }
        }
        MooOnDialogSticker(2,Modifier.align(Alignment.TopCenter)
            .size(if(compact)40.dp else 72.dp,if(compact)24.dp else 44.dp))
        Surface(Modifier.align(Alignment.BottomEnd).size(if(compact)18.dp else 34.dp)
            .testTag("${prefix}-camera"),shape=CircleShape,color=p.raised,
            border=BorderStroke(if(compact)1.4.dp else 2.dp,p.line)) {
            Box(contentAlignment=Alignment.Center) {
                Icon(Icons.Outlined.PhotoCamera,if(compact)tr("Open profile","打开个人资料") else tr("Change photo","更换照片"),
                    Modifier.size(if(compact)11.dp else 19.dp),tint=p.ink)
            }
        }
    }
}

/** Centre the visible emoji rather than its font's unequal bearings or baseline padding. */
@Composable
internal fun MooOnAvatarPreset(preset: String,modifier: Modifier=Modifier,size: Dp=46.dp) {
    val image=remember(preset) {avatarPresetBitmap(preset).asImageBitmap()}
    Image(image,tr("Avatar","头像"),modifier.size(size).testTag("avatar-preset"),contentScale=ContentScale.Fit)
}

/** Load the selected built-in avatar image. */
internal fun avatarPresetBitmap(preset: String): Bitmap {
    val source=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize=128f;textAlign=Paint.Align.CENTER;typeface=Typeface.DEFAULT;color=android.graphics.Color.BLACK
    }
    val baseline=128f-(paint.fontMetrics.ascent+paint.fontMetrics.descent)/2f
    Canvas(source).drawText(preset,128f,baseline,paint)
    val pixels=IntArray(source.width*source.height)
    source.getPixels(pixels,0,source.width,0,0,source.width,source.height)
    var left=source.width;var top=source.height;var right=-1;var bottom=-1
    pixels.forEachIndexed {index,pixel->
        if(pixel ushr 24>0) {
            val x=index%source.width;val y=index/source.width
            left=minOf(left,x);right=maxOf(right,x);top=minOf(top,y);bottom=maxOf(bottom,y)
        }
    }
    if(right<left || bottom<top)return source
    val cropped=Bitmap.createBitmap(source,left,top,right-left+1,bottom-top+1)
    if(cropped!==source)source.recycle()
    return cropped
}
