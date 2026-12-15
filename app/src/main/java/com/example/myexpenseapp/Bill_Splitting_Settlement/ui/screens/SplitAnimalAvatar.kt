package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.sp

/** Bird presets are drawn as heads so platform emoji never add a body. */
@Composable
internal fun SplitAnimalFace(animal: String, modifier: Modifier = Modifier, textSize: Float = 25f) {
    if (animal !in listOf("🐧", "🦉", "🦆", "🐤")) {
        Box(modifier, contentAlignment = Alignment.Center) { Text(animal, fontSize = textSize.sp) }
        return
    }
    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val head = when (animal) {
            "🐧" -> Color(0xFF394657)
            "🦉" -> Color(0xFFAC876B)
            "🦆" -> Color(0xFF8EBB9A)
            else -> Color(0xFFF0CF7C)
        }
        drawOval(head, Offset(w*.12f,h*.10f), Size(w*.76f,h*.78f))
        if (animal == "🐧" || animal == "🦉") {
            drawOval(Color(0xFFF8F0DE),Offset(w*.24f,h*.29f),Size(w*.30f,h*.43f))
            drawOval(Color(0xFFF8F0DE),Offset(w*.46f,h*.29f),Size(w*.30f,h*.43f))
        }
        drawCircle(Color(0xFF26303E),w*.042f,Offset(w*.36f,h*.46f))
        drawCircle(Color(0xFF26303E),w*.042f,Offset(w*.64f,h*.46f))
        drawCircle(Color.White,w*.012f,Offset(w*.35f,h*.445f))
        drawCircle(Color.White,w*.012f,Offset(w*.63f,h*.445f))
        val beak = Path().apply { moveTo(w*.43f,h*.57f);lineTo(w*.57f,h*.57f);lineTo(w*.5f,h*.67f);close() }
        drawPath(beak,Color(0xFFE2A46D))
        drawOval(Color(0xFFD99298).copy(alpha=.55f),Offset(w*.23f,h*.57f),Size(w*.12f,h*.065f))
        drawOval(Color(0xFFD99298).copy(alpha=.55f),Offset(w*.65f,h*.57f),Size(w*.12f,h*.065f))
    }
}
