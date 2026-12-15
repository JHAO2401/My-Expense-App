package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.ui.components.MooOnDialogSticker
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette

/** Draw the mascot artwork for the account summary. */
@Composable
internal fun ProfileSummaryArtwork(balance: Boolean,modifier: Modifier=Modifier) {
    val p=LocalMooOnPalette.current
    Box(modifier.testTag(if(balance)"profile-summary-art-balance" else "profile-summary-art-spending")) {
        Canvas(Modifier.fillMaxSize()) {
            val sx=size.width/100f;val sy=size.height/80f
            fun point(x:Float,y:Float)=Offset(x*sx,y*sy)
            val stroke=Stroke(2.3f*sx)
            if(balance) {
                drawRoundRect(p.wave,point(12f,29f),Size(68f*sx,45f*sy),CornerRadius(9f*sx),style=androidx.compose.ui.graphics.drawscope.Fill)
                drawRoundRect(p.line,point(12f,29f),Size(68f*sx,45f*sy),CornerRadius(9f*sx),style=stroke)
                drawLine(p.line,point(15f,36f),point(77f,36f),2.1f*sx,StrokeCap.Round)
                drawRoundRect(p.highlight,point(64f,43f),Size(23f*sx,18f*sy),CornerRadius(7f*sx))
                drawRoundRect(p.line,point(64f,43f),Size(23f*sx,18f*sy),CornerRadius(7f*sx),style=stroke)
                drawCircle(p.heroInk,3f*sx,point(72f,52f))
            } else {
                val paper=Path().apply {
                    moveTo(24f*sx,25f*sy);lineTo(69f*sx,29f*sy);lineTo(64f*sx,73f*sy)
                    listOf(59f,53f,47f,41f,35f,29f,23f,17f).forEachIndexed {i,x->lineTo(x*sx,(if(i%2==0)70f else 74f)*sy)}
                    lineTo(24f*sx,25f*sy);close()
                }
                drawPath(paper,p.hero);drawPath(paper,p.line,style=stroke)
                listOf(39f to 58f,48f to 57f,57f to 47f).forEach {(y,end)->
                    drawLine(p.accent,point(31f,y),point(end,y+2f),3f*sx,StrokeCap.Round)
                }
            }
            val gold=Color(0xFFF7C653);val goldInk=Color(0xFF86551F)
            fun coins(x:Float,y:Float,width:Float,count:Int) {
                for(level in count-1 downTo 0) {
                    val top=y-level*5f
                    drawRoundRect(gold,point(x,top),Size(width*sx,7f*sy),CornerRadius(2f*sx))
                    drawRoundRect(goldInk,point(x,top),Size(width*sx,7f*sy),CornerRadius(2f*sx),style=Stroke(1.5f*sx))
                    drawOval(gold,point(x,top-3f),Size(width*sx,7f*sy))
                    drawOval(goldInk,point(x,top-3f),Size(width*sx,7f*sy),style=Stroke(1.5f*sx))
                }
            }
            coins(80f,58f,17f,3);coins(69f,69f,22f,2)
        }
        MooOnDialogSticker(2,Modifier.align(Alignment.TopStart).offset(x=8.dp)
            .fillMaxWidth(.72f).fillMaxHeight(.5f))
    }
}
