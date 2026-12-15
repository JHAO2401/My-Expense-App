package com.example.myexpenseapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.example.myexpenseapp.R
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import kotlin.math.roundToInt

private data class WordmarkRegion(val bounds: IntRect,val gold: Rect?)

/** Read the transparent separator below the mascot instead of including its lower outline. */
private fun wordmarkRegion(logo: ImageBitmap): WordmarkRegion {
    val pixels=logo.toPixelMap()
    val left=(logo.width*.06f).toInt()
    val right=(logo.width*.92f).toInt()
    var top=(logo.height*.69f).toInt()
    for(y in (logo.height*.655f).toInt()..(logo.height*.71f).toInt()) {
        if((left until right).none {x->pixels[x,y].alpha>.04f})top=y+1
    }
    var x0=right;var y0=logo.height;var x1=left;var y1=top
    var goldX0=right;var goldY0=logo.height;var goldX1=left;var goldY1=top
    for(y in top until logo.height)for(x in left until right) {
        val colour=pixels[x,y]
        if(colour.alpha>.04f) {
            x0=minOf(x0,x);y0=minOf(y0,y);x1=maxOf(x1,x+1);y1=maxOf(y1,y+1)
            if(colour.red>.62f && colour.green>.42f && colour.blue<colour.green*.85f) {
                goldX0=minOf(goldX0,x);goldY0=minOf(goldY0,y)
                goldX1=maxOf(goldX1,x+1);goldY1=maxOf(goldY1,y+1)
            }
        }
    }
    val bounds=if(x1>x0 && y1>y0)IntRect(x0,y0,x1,y1) else IntRect(left,top,right,logo.height)
    val gold=if(goldX1>goldX0 && goldY1>goldY0)
        Rect(goldX0-2f,goldY0-2f,goldX1+2f,goldY1+2f) else null
    return WordmarkRegion(bounds,gold)
}

/** Original lettering and gold coin; no new bitmap is created or source artwork modified. */
@Composable
internal fun MooOnWordmark(modifier: Modifier=Modifier) {
    val logo=ImageBitmap.imageResource(R.drawable.moo_on_logo)
    val region=remember(logo) {wordmarkRegion(logo)}
    val bounds=region.bounds
    val ink=LocalMooOnPalette.current.ink
    Canvas(modifier.aspectRatio(bounds.width.toFloat()/bounds.height).semantics {contentDescription="Moo On"}) {
        val destination=IntSize(size.width.roundToInt(),size.height.roundToInt())
        val scaleX=size.width/bounds.width;val scaleY=size.height/bounds.height
        val coinLeft=region.gold?.let {((it.left-bounds.left)-it.width*.12f).coerceAtLeast(0f)*scaleX}
            ?: size.width*.5f
        val lettering=Path().apply {
            // The debit card's last corner lies above the first letter in the original artwork.
            moveTo(0f,size.height*.12f);lineTo(coinLeft,size.height*.12f)
            lineTo(coinLeft,0f);lineTo(size.width,0f)
            lineTo(size.width,size.height);lineTo(0f,size.height);close()
        }
        clipPath(lettering) {
            drawImage(logo,srcOffset=bounds.topLeft,srcSize=bounds.size,dstSize=destination,
                colorFilter=ColorFilter.tint(ink),filterQuality=FilterQuality.High)
            region.gold?.let {gold->
                val coin=Path().apply {addOval(Rect((gold.left-bounds.left)*scaleX,(gold.top-bounds.top)*scaleY,
                    (gold.right-bounds.left)*scaleX,(gold.bottom-bounds.top)*scaleY))}
                clipPath(coin) {
                    drawImage(logo,srcOffset=bounds.topLeft,srcSize=bounds.size,dstSize=destination,filterQuality=FilterQuality.High)
                }
            }
        }
    }
}
