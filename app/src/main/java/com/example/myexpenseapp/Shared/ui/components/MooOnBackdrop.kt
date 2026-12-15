package com.example.myexpenseapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.myexpenseapp.R
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import kotlin.math.roundToInt

internal val LocalMooOnBackdrop=staticCompositionLocalOf<ImageBitmap?> {null}

/** One neutral reference-derived image, coloured without allocating a bitmap per theme. */
@Composable
fun Modifier.mooOnBackground(): Modifier {
    val palette=LocalMooOnPalette.current
    val bitmap=LocalMooOnBackdrop.current ?: ImageBitmap.imageResource(R.drawable.moo_on_ambient_background)
    val filter=remember(palette) {
        val base=palette.background
        val glow=palette.backdropGlow
        val matrix=ColorMatrix()
        val channels=listOf(base.red to glow.red,base.green to glow.green,base.blue to glow.blue)
        channels.forEachIndexed {row,(low,high)->
            val delta=high-low
            matrix[row,0]=delta*.2126f
            matrix[row,1]=delta*.7152f
            matrix[row,2]=delta*.0722f
            matrix[row,3]=0f
            matrix[row,4]=low*255f
        }
        ColorFilter.colorMatrix(matrix)
    }
    return drawWithCache {
        // Centre crop the portrait: no stretch, uncovered strip, or scroll-dependent positioning.
        val scale=maxOf(size.width/bitmap.width,size.height/bitmap.height)
        val width=(size.width/scale).roundToInt().coerceIn(1,bitmap.width)
        val height=(size.height/scale).roundToInt().coerceIn(1,bitmap.height)
        val sourceOffset=IntOffset((bitmap.width-width)/2,(bitmap.height-height)/2)
        val sourceSize=IntSize(width,height)
        val destination=IntSize(size.width.roundToInt(),size.height.roundToInt())
        onDrawBehind {
            drawRect(palette.background)
            drawImage(bitmap,srcOffset=sourceOffset,srcSize=sourceSize,
                dstSize=destination,colorFilter=filter)
        }
    }
}
