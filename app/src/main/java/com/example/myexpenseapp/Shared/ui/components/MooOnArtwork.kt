package com.example.myexpenseapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.R
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import com.example.myexpenseapp.ui.theme.MooOnPalette
import kotlin.math.roundToInt

internal val LocalMooOnAtlas=staticCompositionLocalOf<ImageBitmap?> {null}
internal val LocalMooOnWalletAtlas=staticCompositionLocalOf<ImageBitmap?> {null}

/** Flat wallet sprites use the user's first reference; navigation peeks keep their original atlas. */
@Composable
fun MooOnMascot(
    modifier: Modifier=Modifier,
    peek: Boolean=false,
    palette: MooOnPalette=LocalMooOnPalette.current,
    centered: Boolean=!peek
) {
    val atlas=if(peek) LocalMooOnAtlas.current ?: ImageBitmap.imageResource(R.drawable.moo_on_mascots)
        else LocalMooOnWalletAtlas.current ?: ImageBitmap.imageResource(R.drawable.moo_on_wallet_mascots_v2)
    val cell=if(peek)palette.peek else palette.sprite
    val side=atlas.width/3
    val source=remember(atlas,cell,centered) {
        val left=(cell%3)*side
        val top=(cell/3)*side
        if (!centered) IntRect(left,top,left+side,top+side)
        else {
            // Atlas cells have different transparent margins. Centre the visible illustration.
            val pixels=IntArray(side*side)
            atlas.readPixels(pixels,startX=left,startY=top,width=side,height=side)
            var x0=side;var y0=side;var x1=-1;var y1=-1
            pixels.forEachIndexed {index,pixel->
                if ((pixel ushr 24)>24) {
                    val x=index%side;val y=index/side
                    x0=minOf(x0,x);y0=minOf(y0,y);x1=maxOf(x1,x);y1=maxOf(y1,y)
                }
            }
            if(x1<x0) IntRect(left,top,left+side,top+side)
            else IntRect(left+x0,top+y0,left+x1+1,top+y1+1)
        }
    }
    Canvas(modifier) {
        val scale=if(centered) minOf(size.width/source.width,size.height/source.height)*.74f else 1f
        val target=if(centered) IntSize((source.width*scale).roundToInt(),(source.height*scale).roundToInt())
            else IntSize(size.width.roundToInt(),size.height.roundToInt())
        val offset=if(centered) IntOffset(((size.width-target.width)/2).roundToInt(),((size.height-target.height)/2).roundToInt())
            else IntOffset.Zero
        drawImage(atlas,srcOffset=source.topLeft,srcSize=source.size,dstOffset=offset,dstSize=target)
    }
}

private fun DrawScope.wave(color: Color,y: Float,depth: Float,bottom: Float=y+depth*3) {
    val w=size.width
    val path=Path().apply {
        moveTo(0f,y)
        cubicTo(w*.12f,y-depth,w*.17f,y+depth,w*.31f,y+depth*.2f)
        cubicTo(w*.48f,y-depth,w*.56f,y+depth,w*.69f,y+depth*.3f)
        cubicTo(w*.85f,y-depth,w*.94f,y-depth*.5f,w,y+depth*.5f)
        lineTo(w,bottom);lineTo(0f,bottom);close()
    }
    drawPath(path,color)
}

/** Add the app's small floating animation. */
@Composable
fun Modifier.mooOnLift(radius: Float=22f,palette: MooOnPalette=LocalMooOnPalette.current): Modifier {
    val p=palette
    return drawBehind {
        drawRoundRect(p.line.copy(alpha=if(p.style.dark).18f else .19f),
            topLeft=Offset(0f,4.dp.toPx()),size=size,
            cornerRadius=androidx.compose.ui.geometry.CornerRadius(radius.dp.toPx()))
    }
}

/** Draw the app's paw decoration. */
@Composable
fun MooOnPaw(modifier: Modifier=Modifier,color: Color=LocalMooOnPalette.current.highlight) {
    Canvas(modifier) {
        val w=size.width;val h=size.height
        drawOval(color,Offset(w*.25f,h*.44f),Size(w*.52f,h*.47f))
        listOf(.10f to .24f,.31f to .08f,.57f to .08f,.78f to .25f).forEach { (x,y)->
            withTransform({rotate((x-.45f)*40,Offset(w*(x+.08f),h*(y+.13f)))}) {
                drawOval(color,Offset(w*x,h*y),Size(w*.18f,h*.25f))
            }
        }
    }
}

/** Draw a small decorative flourish. */
@Composable
fun MooOnFlourish(modifier: Modifier=Modifier) {
    val p=LocalMooOnPalette.current
    Canvas(modifier) {
        val color=if(p.style==AppearanceStyle.SILVER)p.accent else Color(0xFFF2C24E)
        if(p.style==AppearanceStyle.GOLD || p.style==AppearanceStyle.SILVER) {
            val path=Path().apply {
                moveTo(size.width*.5f,0f);quadraticTo(size.width*.55f,size.height*.45f,size.width,size.height*.5f)
                quadraticTo(size.width*.55f,size.height*.55f,size.width*.5f,size.height)
                quadraticTo(size.width*.45f,size.height*.55f,0f,size.height*.5f)
                quadraticTo(size.width*.45f,size.height*.45f,size.width*.5f,0f);close()
            }
            drawPath(path,color)
        } else {
            drawLine(color,Offset(size.width*.15f,size.height*.6f),Offset(size.width*.35f,size.height*.1f),3.dp.toPx(),StrokeCap.Round)
            drawLine(color,Offset(size.width*.5f,size.height*.7f),Offset(size.width*.8f,size.height*.35f),3.dp.toPx(),StrokeCap.Round)
            drawLine(color,Offset(size.width*.6f,size.height*.95f),Offset(size.width*.95f,size.height*.9f),3.dp.toPx(),StrokeCap.Round)
        }
    }
}

/** Draw the background waves on a card. */
@Composable
fun MooOnCardWaves(modifier: Modifier=Modifier,palette: MooOnPalette=LocalMooOnPalette.current) {
    Canvas(modifier) {
        wave(palette.highlight.copy(alpha=.48f),size.height*.70f,size.height*.06f,bottom=size.height)
    }
}
