package com.example.myexpenseapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.*
import com.example.myexpenseapp.R
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import kotlin.math.roundToInt

internal val LocalMooOnDialogAtlas=staticCompositionLocalOf<ImageBitmap?> {null}

/** List the mascot images used by dialogs. */
internal enum class MooOnDialogArt(val header: Int,val footer: Int?=null) {
    GENERAL(2), BILL(0), BILL_DETAILS(0,3), RECORD(1,6), RECEIPT_VIEW(1), GROUP(2),
    BUDGET(8,7), SAVINGS(4), NOTIFICATIONS(2,5)
}

/** Only cool blue accessory pixels change; cream fur, peach ears, ink and coins stay intact. */
internal fun recolourDialogAccessory(pixel: Int,accent: Color): Int {
    val r=(pixel ushr 16) and 255;val g=(pixel ushr 8) and 255;val b=pixel and 255
    if(b-r<=8 || g-r<=4)return pixel
    val coverage=minOf((b-r-8)/24f,(g-r-4)/18f).coerceIn(0f,1f)
    val brightness=maxOf(r,g,b)/255f
    val base=199/255f
    val shade=if(brightness<base)brightness/base else 1f
    val highlight=if(brightness>base)(brightness-base)/(1f-base) else 0f
    fun channel(original: Int,target: Float): Int {
        val themed=(target*shade*(1f-highlight)+highlight)*255f
        return (original+(themed-original)*coverage).roundToInt().coerceIn(0,255)
    }
    return (pixel and (255 shl 24)) or (channel(r,accent.red) shl 16) or
        (channel(g,accent.green) shl 8) or channel(b,accent.blue)
}

/** Show the dialog's mascot illustration. */
@Composable
internal fun MooOnDialogSticker(cell: Int,modifier: Modifier=Modifier) {
    val atlas=LocalMooOnDialogAtlas.current ?: ImageBitmap.imageResource(R.drawable.moo_on_dialog_mascots)
    val palette=LocalMooOnPalette.current
    val accent=if(palette.style.dark)palette.accent else lerp(palette.wave,palette.accent,.28f)
    val source=remember(atlas,cell) {
        val side=atlas.width/3;val left=cell%3*side;val top=cell/3*side
        val pixels=IntArray(side*side)
        atlas.readPixels(pixels,startX=left,startY=top,width=side,height=side)
        var x0=side;var y0=side;var x1=-1;var y1=-1
        pixels.forEachIndexed {index,pixel->if((pixel ushr 24)>24) {
            val x=index%side;val y=index/side
            x0=minOf(x0,x);y0=minOf(y0,y);x1=maxOf(x1,x);y1=maxOf(y1,y)
        }}
        if(x1<x0)IntRect(left,top,left+side,top+side)
        else IntRect(left+x0,top+y0,left+x1+1,top+y1+1)
    }
    val themed=remember(atlas,source,accent) {
        val pixels=IntArray(source.width*source.height)
        atlas.readPixels(pixels,startX=source.left,startY=source.top,width=source.width,height=source.height)
        pixels.indices.forEach {index->pixels[index]=recolourDialogAccessory(pixels[index],accent)}
        android.graphics.Bitmap.createBitmap(pixels,source.width,source.height,android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    Canvas(modifier) {
        val scale=minOf(size.width/source.width,size.height/source.height)
        val target=IntSize((source.width*scale).roundToInt(),(source.height*scale).roundToInt())
        drawImage(themed,srcOffset=IntOffset.Zero,srcSize=source.size,
            dstOffset=IntOffset(((size.width-target.width)/2).roundToInt(),((size.height-target.height)/2).roundToInt()),
            dstSize=target)
    }
}
