package com.tmusic.app

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * زجاج متكيّف: المحتوى الحقيقي يمتد تحت الشريط السفلي والمشغّل المصغّر (لا حدّ فاصل)،
 * فيُموَّه ما خلف الزجاج فعلاً. التمويه: بسيط عند السكون، وحركي (اتجاهي) عند الانتقال أو التمرير.
 * يعمل من Android 12 (API 31) فما فوق؛ في الأقدم يُستخدم الزجاج العادي بلا تعطّل.
 */
class Backdrop(val src: GraphicsLayer, val blur: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
    val rx = Animatable(REST)
    val ry = Animatable(REST)
    private var job: Job? = null

    /** دفعة تمويه حركي ثم عودة ناعمة للتمويه البسيط. x أفقي (للانتقال)، y عمودي (للتمرير). */
    fun kick(scope: CoroutineScope, x: Float, y: Float) {
        job?.cancel()
        job = scope.launch {
            launch { rx.snapTo(maxOf(rx.value, x)); rx.animateTo(REST, tween(560)) }
            launch { ry.snapTo(maxOf(ry.value, y)); ry.animateTo(REST, tween(560)) }
        }
    }

    companion object { const val REST = 30f }
}

object BackdropHolder { var bd: Backdrop? = null }

/** ارتفاع الشريط السفلي: تضيفه القوائم إلى حشوتها السفلية كي لا يغطي الزجاج آخر عنصر. */
val LocalBarInset = compositionLocalOf { 0.dp }

@Composable
fun rememberBackdrop(): Backdrop {
    val src = rememberGraphicsLayer()
    val blur = rememberGraphicsLayer()
    return remember { Backdrop(src, blur) }
}

fun Modifier.backdropSource(bd: Backdrop): Modifier = this
    .onGloballyPositioned { bd.origin = it.positionInRoot() }
    .drawWithContent {
        if (Build.VERSION.SDK_INT >= 31) {
            bd.blur.renderEffect = BlurEffect(bd.rx.value.coerceAtLeast(1f), bd.ry.value.coerceAtLeast(1f), TileMode.Clamp)
            bd.src.record { this@drawWithContent.drawContent() }
            drawLayer(bd.src)
            bd.blur.record { drawLayer(bd.src) }
        } else drawContent()
    }

/** يُوضع قبل .glass(...) مباشرة: يرسم المحتوى الحقيقي المموّه خلف الزجاج. */
fun Modifier.backdropBehind(shape: Shape, extraBlur: Dp = 0.dp): Modifier = composed {
    val bd = BackdropHolder.bd
    if (bd == null || Build.VERSION.SDK_INT < 31) this
    else {
        var pos by remember { mutableStateOf(Offset.Zero) }
        val lens = if (Build.VERSION.SDK_INT >= 33) rememberGraphicsLayer() else null
        val shader = remember { if (Build.VERSION.SDK_INT >= 33) RefractShader.create() else null }
        this.onGloballyPositioned { pos = it.positionInRoot() }.clip(shape).drawBehind {
            val o = pos - bd.origin
            // قاعدة شبه معتمة تخفي المحتوى الحاد خلف الزجاج، فلا تُقرأ الكلمات تحته
            drawRect(TM.Ink)
            if (lens != null && shader != null && RefractShader.enabled) {
                // انكسار حقيقي عند الحواف + لمعة تتبع الضوء (Android 13+)
                val outline = shape.createOutline(size, layoutDirection, this)
                val r = (outline as? androidx.compose.ui.graphics.Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x
                    ?: (minOf(size.width, size.height) / 2f)
                val bevel = minOf(26.dp.toPx(), minOf(size.width, size.height) / 2f)
                lens.renderEffect = RefractShader.effect(shader, size.width, size.height, r, bevel, 22.dp.toPx(), Light.lx, Light.ly,
                    (2.5f + 14f * Glass.tint).dp.toPx() + extraBlur.toPx() + (bd.ry.value - Backdrop.REST).coerceAtLeast(0f) * 0.3f)
                lens.record { translate(-o.x, -o.y) { drawLayer(bd.src) } }
                drawLayer(lens)
            } else {
                translate(-o.x, -o.y) { drawLayer(bd.blur) }
            }
        }
    }
}
