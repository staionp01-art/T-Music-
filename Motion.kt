package com.tmusic.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * دخول ناعم على طريقة LastWave: كل عنصر يظهر بتأخير بسيط، يصعد من الأسفل بنابض،
 * ويكبر من 92% إلى 100% مع تلاشٍ. يعمل مرة واحدة عند أول ظهور للعنصر.
 * index يُقصّ عند 9 كي لا تتأخر العناصر البعيدة في القوائم الطويلة.
 */
@Composable
fun Modifier.enter(index: Int = 0, rise: Float = 36f): Modifier {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(45L * index.coerceIn(0, 9))
        a.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 260f))
    }
    return this.graphicsLayer {
        val v = a.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * rise
        val s = 0.92f + 0.08f * v
        scaleX = s; scaleY = s
    }
}

/** دخول من أسفل الشاشة (للشريط السفلي والمشغّل المصغّر): ينزلق للأعلى بنابض مرن. */
@Composable
fun Modifier.enterFromBottom(delayMs: Long = 0L, distance: Float = 140f): Modifier {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(delayMs)
        a.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 220f))
    }
    return this.graphicsLayer {
        val v = a.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * distance
        val s = 0.9f + 0.1f * v
        scaleX = s; scaleY = s
    }
}

/**
 * بطاقة زجاجية خفيفة للقوائم والإعدادات (بلا أخذ عيّنة من الخلفية، فلا تُثقل التمرير):
 * تعبئة شفافة متدرّجة + لمعة علوية + حافة ضوء رفيعة.
 */
fun Modifier.glassCard(corner: Dp = 22.dp, strength: Float = 1f): Modifier =
    this.clip(RoundedCornerShape(corner)).drawBehind {
        val light = TM.isLight
        val rim = if (light) Color.Black else Color.White
        val rk = if (light) 0.35f else 1f
        val r = androidx.compose.ui.geometry.CornerRadius(corner.toPx())
        drawRoundRect(TM.Surface.copy(alpha = 0.62f * strength), cornerRadius = r)
        drawRoundRect(
            Brush.verticalGradient(
                listOf(rim.copy(alpha = 0.10f * rk * strength), rim.copy(alpha = 0.02f * rk * strength)),
                startY = 0f, endY = size.height
            ),
            cornerRadius = r
        )
        drawRoundRect(
            Brush.linearGradient(
                listOf(rim.copy(alpha = 0.45f * rk), rim.copy(alpha = 0.04f * rk), rim.copy(alpha = 0.18f * rk)),
                start = Offset(0f, 0f), end = Offset(size.width, size.height)
            ),
            cornerRadius = r, style = Stroke(1.dp.toPx())
        )
    }

/** هوامش القوائم: مسافة إضافية في الأسفل كي لا يغطي الشريط الزجاجي آخر عنصر. */
fun listPad(bottom: Dp = 24.dp) = PaddingValues(bottom = bottom)
