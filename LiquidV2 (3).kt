package com.tmusic.app

/*
 * LiquidV2.kt — كل طبقة Liquid Glass الجديدة في ملف واحد:
 *  1) GlassDock  : شريط التنقل v2 (كبسولة + دائرة بحث + عدسة سائلة تتمطط وتتجاوز الحواف)
 *  2) GlassSwitch: مفتاح iOS بعدسة قابلة للسحب
 *  3) liquidDisplace: تأثير Liquid Glass Effect (تشويه الخلفية كـ feDisplacementMap) لأي عنصر
 * (يحل محل GlassDock.kt، ودالة GlassSwitch حُذفت من SettingsUi.kt)
 */

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import kotlinx.coroutines.launch
import androidx.compose.ui.composed
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * شريط التنقل «الزجاجي الحقيقي» لكل أجهزة أندرويد (API 24+):
 *  - دائرة بحث منفصلة بجانب كبسولة الأقسام، تلتحم بها بعنق سائل عند التنقل ثم تنفصل.
 *  - عدسة تكبّر ما تحتها فعلًا (الأيقونات تُعاد رسمها مكبّرة بنفس الجودة) وتتمطط كقطرة ماء أثناء الحركة.
 *  - تشتت لوني (RGB) وضوء حافة على الكبسولة والدائرة والعدسة.
 *  - الانكسار الحقيقي للخلفية يأتي من backdropBehind الموجود (Android 13+)، وفي الأقدم يبقى الزجاج الكثيف.
 */

private const val DOCK_REFRACT = false

/** هندسة الشريط بالبكسل. ترتيب العرض دائمًا من اليسار إلى اليمين، والدائرة في طرف واحد. */
private class DockGeoX(val w: Float, val h: Float, val gap: Float, val circleFirst: Boolean) {
    val r = h / 2f
    val pillW = (w - h - gap).coerceAtLeast(h)
    val pillX = if (circleFirst) h + gap else 0f
    val circleX = if (circleFirst) 0f else pillW + gap
    val slotW = pillW / 4f
    /** اتجاه حركة الدائرة نحو الكبسولة عند الالتحام */
    val dir = if (circleFirst) 1f else -1f
    val circleD = if (circleFirst) 0 else 4
    val centers = FloatArray(5) { d ->
        if (d == circleD) circleX + r
        else pillX + ((if (circleFirst) d - 1 else d) + 0.5f) * slotW
    }
    val widths = FloatArray(5) { d -> if (d == circleD) h else slotW }

    private fun seg(q: Float): Int = q.toInt().coerceIn(0, 3)

    fun centerAt(p: Float): Float {
        val q = p.coerceIn(0f, 4f); val i = seg(q); val f = q - i
        return centers[i] + (centers[i + 1] - centers[i]) * f
    }

    fun widthAt(p: Float): Float {
        val q = p.coerceIn(0f, 4f); val i = seg(q); val f = q - i
        return widths[i] + (widths[i + 1] - widths[i]) * f
    }

    /** من إحداثي x إلى موضع كسري بين الخانات الخمس */
    fun fracOf(x: Float): Float {
        if (x <= centers[0]) return 0f
        if (x >= centers[4]) return 4f
        for (i in 0 until 4) {
            if (x <= centers[i + 1]) return i + (x - centers[i]) / (centers[i + 1] - centers[i])
        }
        return 4f
    }
}

private class LensX(
    val path: Path, val cx: Float, val cy: Float, val lw: Float, val lh: Float,
    val p: Float, val mv: Float
)

/** عنق «الكرة السائلة» بين دائرتين (خوارزمية metaball)؛ v = قوة الالتحام 0..1 */
private fun dockNeck(c1: Offset, r1: Float, c2: Offset, r2: Float, v: Float): Path? {
    val dx = c2.x - c1.x
    val dy = c2.y - c1.y
    val d = sqrt(dx * dx + dy * dy)
    if (v <= 0.01f || d <= abs(r1 - r2) + 0.5f || d > r1 + r2 * 2.5f) return null
    val pi = PI.toFloat()
    val half = pi / 2f
    val u1: Float
    val u2: Float
    if (d < r1 + r2) {
        u1 = acos(((r1 * r1 + d * d - r2 * r2) / (2f * r1 * d)).coerceIn(-1f, 1f))
        u2 = acos(((r2 * r2 + d * d - r1 * r1) / (2f * r2 * d)).coerceIn(-1f, 1f))
    } else { u1 = 0f; u2 = 0f }
    val base = atan2(dy, dx)
    val spread = acos(((r1 - r2) / d).coerceIn(-1f, 1f))
    val a1 = base + u1 + (spread - u1) * v
    val a2 = base - u1 - (spread - u1) * v
    val a3 = base + pi - u2 - (pi - u2 - spread) * v
    val a4 = base - pi + u2 + (pi - u2 - spread) * v
    fun pt(c: Offset, a: Float, r: Float) = Offset(c.x + r * cos(a), c.y + r * sin(a))
    val p1a = pt(c1, a1, r1); val p1b = pt(c1, a2, r1)
    val p2a = pt(c2, a3, r2); val p2b = pt(c2, a4, r2)
    val total = r1 + r2
    var d2 = minOf(v * 2.4f, (p1a - p2a).getDistance() / total)
    d2 *= minOf(1f, d * 2f / total)
    val k1 = r1 * d2; val k2 = r2 * d2
    val h1 = pt(p1a, a1 - half, k1); val h2 = pt(p2a, a3 + half, k2)
    val h3 = pt(p2b, a4 - half, k2); val h4 = pt(p1b, a2 + half, k1)
    return Path().apply {
        moveTo(p1a.x, p1a.y)
        cubicTo(h1.x, h1.y, h2.x, h2.y, p2a.x, p2a.y)
        lineTo(p2b.x, p2b.y)
        cubicTo(h3.x, h3.y, h4.x, h4.y, p1b.x, p1b.y)
        close()
    }
}

/** تشتت لوني على حافة الزجاج: ثلاث حلقات رفيعة (أحمر/أخضر/أزرق) بإزاحة صغيرة، تعمل على كل الإصدارات. */
private fun Modifier.dispersionRimX(corner: Dp, strength: Float = 1f): Modifier = drawWithContent {
    drawContent()
    if (Glass.tier == 0) return@drawWithContent
    val cols = listOf(Color(0xFFFF4D6D), Color(0xFF5CFF9D), Color(0xFF4DA3FF))
    val blend = if (TM.isLight) BlendMode.SrcOver else BlendMode.Plus
    val sw = 1.1.dp.toPx()
    cols.forEachIndexed { i, c ->
        val inset = (0.6f + i * 0.9f).dp.toPx()
        drawRoundRect(
            color = c,
            topLeft = Offset(inset, inset),
            size = Size(size.width - 2f * inset, size.height - 2f * inset),
            cornerRadius = CornerRadius((corner.toPx() - inset).coerceAtLeast(0f)),
            style = Stroke(sw),
            alpha = (if (TM.isLight) 0.16f else 0.22f) * strength,
            blendMode = blend
        )
    }
}

@Composable
fun GlassDock(tab: Int, badge: Int = 0, insets: Boolean = true, onTab: (Int) -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val items = listOf(
        Triple("الرئيسية", Icons.Rounded.Home, 0), Triple("مكتبتي", Icons.Rounded.LibraryMusic, 2),
        Triple("التنزيلات", Icons.Rounded.Download, 3), Triple("الإعدادات", Icons.Rounded.Settings, 4),
        Triple("البحث", Icons.Rounded.Search, 1)
    )
    // ترتيب العرض من اليسار لليمين: في العربية تنعكس القائمة فتظهر دائرة البحث في أقصى اليسار
    val disp = if (rtl) items.reversed() else items
    val selDisp = disp.indexOfFirst { it.third == tab }.coerceAtLeast(0)
    val circleD = if (rtl) 0 else 4

    val dragState = remember { mutableStateOf<Float?>(null) }
    val held = remember { derivedStateOf { dragState.value != null } }
    val settled = animateFloatAsState(selDisp.toFloat(), spring(dampingRatio = 0.62f, stiffness = 300f), label = "dock-pos")
    val swell = animateFloatAsState(if (held.value) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "dock-swell")
    val shown = remember(selDisp) { derivedStateOf { dragState.value?.let { Math.round(it).coerceIn(0, 4) } ?: selDisp } }

    // التحام الدائرة بالكبسولة عند الانتقال من/إلى البحث، ثم انفصالها بنابض مرتد
    val pull = remember { Animatable(0f) }
    val prevSel = remember { intArrayOf(selDisp) }
    LaunchedEffect(selDisp) {
        val was = prevSel[0]
        prevSel[0] = selDisp
        if (was != selDisp && (selDisp == circleD || was == circleD)) {
            pull.snapTo(0f)
            pull.animateTo(1f, tween(140))
            pull.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 150f))
        }
    }

    val haptic = LocalHapticFeedback.current
    // طرفا الخط السفلي: المقدمة سريعة والذيل متأخر فيتمطط الخط كالسائل
    val lead = animateFloatAsState(selDisp.toFloat(), spring(dampingRatio = 0.8f, stiffness = 600f), label = "dock-lead")
    val tail = animateFloatAsState(selDisp.toFloat(), spring(dampingRatio = 0.85f, stiffness = 130f), label = "dock-tail")
    val lensLayer = rememberGraphicsLayer()
    // مظلّل الانكسار يشوّه أيقونة الشريط وكلمته (يبعدهما نحو الحافة)؛ نعطّله هنا ونستعمل تكبيراً نظيفاً داخل العدسة.
    val lensShader = remember { if (DOCK_REFRACT && Build.VERSION.SDK_INT >= 33) RefractShader.create() else null }
    val goTab by rememberUpdatedState(onTab)
    val contentLayer = rememberGraphicsLayer()
    val trueLens = Build.VERSION.SDK_INT >= 29
    val density = LocalDensity.current

    Box(Modifier.fillMaxWidth().enterFromBottom(0L, 110f).then(if (insets) Modifier.navigationBarsPadding() else Modifier).padding(horizontal = 16.dp, vertical = 8.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(66.dp)) {
                val geo = remember(maxWidth, rtl) { with(density) { DockGeoX(maxWidth.toPx(), 66.dp.toPx(), 10.dp.toPx(), rtl) } }
                val pillWdp = with(density) { geo.pillW.toDp() }
                val slotDp = with(density) { geo.slotW.toDp() }
                val gapDp = with(density) { geo.gap.toDp() }
                val pillShape = RoundedCornerShape(33.dp)

                /** موضع العدسة وشكلها الآن: تتمطط كقطرة أثناء الحركة وتنتفخ عند اللمس */
                fun DrawScope.lensNow(): LensX {
                    val p = (dragState.value ?: settled.value).coerceIn(0f, 4f)
                    val sw = swell.value
                    val mv = abs(selDisp - p).coerceAtMost(1.5f)
                    val wgt = if (geo.circleD == 4) (p - 3f).coerceIn(0f, 1f) else (1f - p).coerceIn(0f, 1f)
                    val cx = geo.centerAt(p) + geo.dir * pull.value * geo.gap * wgt
                    // v2: عدسة بطول الكبسولة تقريباً، تتمطط أفقياً كالقطرة أثناء الحركة وتتجاوز حدود الكبسولة عند اللمس
                    val lw = (geo.widthAt(p) - 4.dp.toPx()) * (1f + 0.45f * minOf(mv, 1f) + 0.12f * sw)
                    val lh = size.height * (1f + 0.06f * minOf(mv, 1f) + 0.10f * sw)
                    val cy = size.height / 2f
                    val rad = minOf(lw, lh) / 2f
                    val path = Path().apply {
                        addRoundRect(RoundRect(cx - lw / 2f, cy - lh / 2f, cx + lw / 2f, cy + lh / 2f, rad, rad))
                    }
                    return LensX(path, cx, cy, lw, lh, p, mv)
                }

                Box(
                    Modifier.fillMaxSize()
                        .graphicsLayer { val k = 1f + 0.025f * swell.value; scaleX = k; scaleY = k }
                        .pointerInput(geo, rtl) {
                            var last = -1
                            detectDragGestures(
                                onDragStart = { o ->
                                    val f = geo.fracOf(o.x); dragState.value = f; last = Math.round(f)
                                },
                                onDrag = { c, _ ->
                                    c.consume()
                                    val f = geo.fracOf(c.position.x); dragState.value = f
                                    if (Math.round(f) != last) { last = Math.round(f); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                },
                                onDragEnd = {
                                    dragState.value?.let { goTab(disp[Math.round(it).coerceIn(0, 4)].third) }
                                    dragState.value = null
                                },
                                onDragCancel = { dragState.value = null }
                            )
                        }
                ) {
                    // 1) جسم الكبسولة (الأقسام الأربعة)
                    Box(
                        Modifier.offset { IntOffset(geo.pillX.roundToInt(), 0) }
                            .width(pillWdp).fillMaxHeight()
                            .liquidDisplace(2.5f)
                            .snowCap(33.dp)
                            .backdropBehind(pillShape)
                            .glass(pillShape, strength = 1.3f)
                            .dispersionRimX(33.dp)
                    )
                    // 2) دائرة البحث وحدها بجانب الكبسولة
                    Box(
                        Modifier.offset { IntOffset((geo.circleX + geo.dir * pull.value * geo.gap).roundToInt(), 0) }
                            .size(66.dp)
                            .liquidDisplace(2.5f)
                            .backdropBehind(pillShape)
                            .glass(pillShape, strength = 1.3f)
                            .dispersionRimX(33.dp)
                    )
                    // 3) الأيقونات؛ على Android 10+ نسجّلها في طبقة ونترك فجوة تحت العدسة (تظهر مكبّرة داخلها)
                    Row(
                        Modifier.fillMaxSize().drawWithContent {
                            if (trueLens) {
                                contentLayer.record { this@drawWithContent.drawContent() }
                                val l = lensNow()
                                clipPath(l.path, ClipOp.Difference) { drawLayer(contentLayer) }
                            } else drawContent()
                        }
                    ) {
                        for (d in 0..4) {
                            val (label, icon, id) = disp[d]
                            val isCircle = d == geo.circleD
                            val sel = shown.value == d
                            // اللون يتبع العدسة أثناء مرورها
                            val near = (1f - abs((dragState.value ?: settled.value) - d)).coerceIn(0f, 1f)
                            val col = lerp(TM.Text.copy(0.92f), TM.Violet, near)
                            val pulse = remember { Animatable(0f) }
                            var tick by remember { mutableIntStateOf(0) }
                            LaunchedEffect(sel, tick) {
                                if (sel) { pulse.snapTo(0f); pulse.animateTo(1f, tween(620, easing = LinearEasing)) }
                            }
                            Column(
                                Modifier.width(if (isCircle) 66.dp else slotDp).fillMaxHeight()
                                    .graphicsLayer {
                                        // أقدم من Android 10: تكبير ناعم للأيقونة القريبة من العدسة بدل التكبير الحقيقي
                                        if (!trueLens) {
                                            val dist = abs((dragState.value ?: settled.value) - d)
                                            val k = 1f + 0.16f * (1f - dist).coerceIn(0f, 1f)
                                            scaleX = k; scaleY = k
                                        }
                                        if (isCircle) translationX = geo.dir * pull.value * geo.gap
                                    }
                                    .clip(RoundedCornerShape(28.dp))
                                    .lensPress(1.06f) { tick++; onTab(id) },
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                            ) {
                                Box {
                                    Icon(icon, null, Modifier.size(if (isCircle) 27.dp else 25.dp).graphicsLayer {
                                        val pv = pulse.value
                                        val s = sin(PI * pv).toFloat()
                                        val wob = sin(2.0 * PI * pv).toFloat() * (1f - pv)
                                        when (id) {
                                            3 -> { translationY = 9.dp.toPx() * s; alpha = 1f - 0.35f * s; scaleY = 1f + 0.12f * s }
                                            0 -> { translationY = -5.dp.toPx() * s; scaleX = 1f + 0.22f * s; scaleY = 1f + 0.22f * s; rotationZ = 10f * wob }
                                            // الإعدادات: دوران الترس كالكرة الأرضية في الفيديو
                                            4 -> { val e = pv * pv * (3f - 2f * pv); rotationZ = 180f * e; scaleX = 1f + 0.14f * s; scaleY = 1f + 0.14f * s }
                                            // مكتبتي: ارتداد خفيف للأغنية
                                            2 -> { translationY = -4.dp.toPx() * s; scaleX = 1f + 0.12f * s; scaleY = 1f + 0.12f * s; rotationZ = 6f * wob }
                                            // البحث: تأرجح العدسة المكبّرة
                                            else -> { scaleX = 1f + 0.20f * s; scaleY = 1f + 0.20f * s; rotationZ = 16f * wob }
                                        }
                                    }, tint = col)
                                    if (id == 3 && badge > 0) Box(
                                        Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-4).dp).size(16.dp)
                                            .clip(RoundedCornerShape(8.dp)).drawBehind { drawRect(Color(0xFFFF453A)) },
                                        contentAlignment = Alignment.Center
                                    ) { Text(badge.toString(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TM.Text) }
                                }
                                if (!isCircle) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(label, fontSize = 11.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium, color = col, maxLines = 1)
                                }
                            }
                            // الفجوة بين الدائرة والكبسولة
                            if (d == (if (rtl) 0 else 3)) Spacer(Modifier.width(gapDp))
                        }
                    }
                    // 4) العنق السائل + العدسة المكبّرة + الحواف + الخط السفلي المتحرك
                    Box(
                        Modifier.fillMaxSize().drawBehind {
                            val l = lensNow()
                            val sw = swell.value
                            val rimC = if (TM.isLight) Color.Black else Color.White
                            val rk = if (TM.isLight) 0.4f else 1f

                            // عنق الالتحام بين الدائرة والكبسولة
                            val v = (0.55f * pull.value).coerceIn(0f, 0.6f)
                            if (v > 0.02f) {
                                val cyy = size.height / 2f
                                val cc = geo.circleX + geo.r + geo.dir * pull.value * geo.gap
                                val pc = if (rtl) geo.pillX + geo.r else geo.pillX + geo.pillW - geo.r
                                val a = if (rtl) Offset(cc, cyy) else Offset(pc, cyy)
                                val b = if (rtl) Offset(pc, cyy) else Offset(cc, cyy)
                                dockNeck(a, geo.r, b, geo.r, v)?.let {
                                    drawPath(it, TM.Surface.copy(alpha = 0.75f))
                                    drawPath(it, rimC.copy(alpha = 0.10f * rk))
                                    drawPath(it, rimC.copy(alpha = 0.45f * rk), style = Stroke(1.2.dp.toPx()))
                                }
                            }

                            // جسم العدسة + المحتوى المكبّر بنفس الجودة (يُعاد رسمه لا يُمدَّد)
                            clipPath(l.path) {
                                drawRect(
                                    Brush.verticalGradient(
                                        listOf(rimC.copy(alpha = 0.20f * rk), rimC.copy(alpha = 0.05f * rk)),
                                        startY = l.cy - l.lh / 2f, endY = l.cy + l.lh / 2f
                                    )
                                )
                                if (trueLens && lensShader == null) {
                                    val mag = 1.12f + 0.08f * sw
                                    withTransform({ scale(mag, mag, Offset(l.cx, l.cy)) }) { drawLayer(contentLayer) }
                                }
                            }

                            // عدسة حقيقية (Android 13+): تكبير + انكسار وتشتت عند الحافة
                            if (lensShader != null && RefractShader.enabled) {
                                val left = (l.cx - l.lw / 2f).roundToInt()
                                val top = (l.cy - l.lh / 2f).roundToInt()
                                val sz = IntSize(l.lw.roundToInt().coerceAtLeast(1), l.lh.roundToInt().coerceAtLeast(1))
                                val mag = 1.10f + 0.08f * sw + 0.04f * minOf(l.mv, 1f)
                                lensLayer.renderEffect = RefractShader.effect(
                                    lensShader, sz.width.toFloat(), sz.height.toFloat(), minOf(l.lw, l.lh) / 2f,
                                    minOf(l.lw, l.lh) * 0.12f, 4.dp.toPx(), Light.lx, Light.ly
                                )
                                lensLayer.record(size = sz) {
                                    withTransform({
                                        translate(-left.toFloat(), -top.toFloat())
                                        scale(mag, mag, Offset(l.cx, l.cy))
                                    }) { drawLayer(contentLayer) }
                                }
                                lensLayer.topLeft = IntOffset(left, top)
                                drawLayer(lensLayer)
                            }

                            // حافة لامعة تتبع اتجاه الضوء
                            val hw = l.lw / 2f; val hh = l.lh / 2f
                            val ln = sqrt(Light.lx * Light.lx + Light.ly * Light.ly).coerceAtLeast(0.001f)
                            val ux = Light.lx / ln; val uy = Light.ly / ln
                            val ext = abs(ux) * hw + abs(uy) * hh
                            drawPath(
                                l.path,
                                Brush.linearGradient(
                                    listOf(rimC.copy(alpha = 0.75f * rk), rimC.copy(alpha = 0.06f * rk), rimC.copy(alpha = 0.30f * rk)),
                                    start = Offset(l.cx + ux * ext, l.cy + uy * ext), end = Offset(l.cx - ux * ext, l.cy - uy * ext)
                                ),
                                style = Stroke(1.4.dp.toPx())
                            )
                            // حافة قوس قزح تقوى عند اللمس
                            drawPath(
                                l.path,
                                Brush.sweepGradient(
                                    listOf(Color(0xFF64D2FF), Color(0xFFFF7AD9), Color(0xFFFFE066), Color(0xFF64D2FF)),
                                    center = Offset(l.cx, l.cy)
                                ),
                                alpha = 0.18f + 0.55f * sw, style = Stroke(1.6.dp.toPx())
                            )
                            // تشتت لوني داخلي على حافة العدسة
                            if (Glass.tier > 0) {
                                val cols = listOf(Color(0xFFFF4D6D), Color(0xFF5CFF9D), Color(0xFF4DA3FF))
                                val blend = if (TM.isLight) BlendMode.SrcOver else BlendMode.Plus
                                cols.forEachIndexed { i, c ->
                                    val inset = (1.0f + i * 1.0f).dp.toPx()
                                    drawRoundRect(
                                        color = c,
                                        topLeft = Offset(l.cx - l.lw / 2f + inset, l.cy - l.lh / 2f + inset),
                                        size = Size((l.lw - 2f * inset).coerceAtLeast(1f), (l.lh - 2f * inset).coerceAtLeast(1f)),
                                        cornerRadius = CornerRadius((minOf(l.lw, l.lh) / 2f - inset).coerceAtLeast(0f)),
                                        style = Stroke(1.dp.toPx()),
                                        alpha = (if (TM.isLight) 0.14f else 0.20f) + 0.25f * sw,
                                        blendMode = blend
                                    )
                                }
                            }

                            // الخط السفلي السائل + قطرة تنفصل خلف العدسة
                            val lineCol = TM.Violet
                            val x1 = geo.centerAt(lead.value)
                            val x2 = geo.centerAt(tail.value)
                            val half = 9.dp.toPx()
                            val from = minOf(x1, x2) - half
                            val len = abs(x1 - x2) + 2f * half
                            val thick = (3.5f - 1.5f * (abs(x1 - x2) / geo.slotW).coerceAtMost(1f)).dp.toPx()
                            drawRoundRect(lineCol, Offset(from, size.height - 4.dp.toPx() - thick / 2f), Size(len, thick), CornerRadius(thick / 2f))
                            val drop = 8.dp.toPx() * minOf(l.mv, 1f)
                            if (drop > 2f) {
                                val dc = Offset(x2, l.cy)
                                val lc = Offset(l.cx, l.cy)
                                val water = rimC.copy(alpha = 0.22f * rk)
                                dockNeck(lc, l.lh * 0.35f, dc, drop, 0.5f)?.let { drawPath(it, water) }
                                drawCircle(water, drop, dc)
                                drawCircle(rimC.copy(alpha = 0.6f * rk), drop, dc, style = Stroke(1.dp.toPx()))
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * مفتاح Liquid Glass بأسلوب iOS الجديد: مسار 64×28، ومقبض كبسولة بيضاء يتحول عند اللمس إلى عدسة شفافة
 * أكبر من المسار (تكبّر المسار تحتها وتكسر الضوء على حافتها)، ويمكن سحبه أو النقر عليه، ويستقر بنابض.
 * ينعكس مع اتجاه اللغة كما في iOS (في العربية يكون «مفعّل» جهة اليسار).
 */
@Composable
fun GlassSwitch(checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val cb by rememberUpdatedState(onChange)
    val ck by rememberUpdatedState(checked)
    var pressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    // pos: 0 = مغلق .. 1 = مفعّل (منطقياً، الاتجاه البصري يُحسب عند الرسم)
    val pos = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) {
        if (!dragging) pos.animateTo(if (checked) 1f else 0f, spring(dampingRatio = 0.66f, stiffness = 380f))
    }
    val lens by animateFloatAsState(if (pressed || dragging) 1f else 0f, spring(dampingRatio = 0.58f, stiffness = 380f), label = "sw-lens")
    val trackLayer = rememberGraphicsLayer()
    val lensLayer = rememberGraphicsLayer()
    val shader = remember { if (android.os.Build.VERSION.SDK_INT >= 33) RefractShader.create() else null }
    val offCol = if (TM.isLight) Color(0xFFE9E9EA) else Color(0xFF39393D)
    val onCol = Color(0xFF30D158)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(
            modifier.size(width = 64.dp, height = 38.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                        onTap = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); cb(!ck) }
                    )
                }
                .pointerInput(rtl) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            val target = pos.value > 0.5f
                            if (target != ck) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); cb(target) }
                            scope.launch { pos.animateTo(if (target) 1f else 0f, spring(dampingRatio = 0.66f, stiffness = 380f)) }
                        },
                        onDragCancel = {
                            dragging = false
                            scope.launch { pos.animateTo(if (ck) 1f else 0f, spring(dampingRatio = 0.66f, stiffness = 380f)) }
                        },
                        onHorizontalDrag = { c, dx ->
                            c.consume()
                            val travel = (size.width - 44.dp.toPx()).coerceAtLeast(1f)
                            val d = dx / travel * (if (rtl) -1f else 1f)
                            scope.launch { pos.snapTo((pos.value + d).coerceIn(0f, 1f)) }
                        }
                    )
                }
        ) {
            val w = size.width
            val trackH = 28.dp.toPx()
            val top = (size.height - trackH) / 2f
            val cy = size.height / 2f
            val p = pos.value.coerceIn(0f, 1f)
            val vis = if (rtl) 1f - p else p          // الموضع البصري من اليسار إلى اليمين
            val trackCol = lerp(offCol, onCol, p)

            trackLayer.record {
                drawRoundRect(trackCol, Offset(0f, top), Size(w, trackH), CornerRadius(trackH / 2f))
                // ظل داخلي خفيف يعطي عمقاً للمسار
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), startY = top, endY = top + trackH * 0.6f),
                    Offset(0f, top), Size(w, trackH), CornerRadius(trackH / 2f)
                )
            }
            drawLayer(trackLayer)

            // المقبض: كبسولة بيضاء في الراحة، وعدسة أكبر من المسار عند اللمس
            val thumbW = (38f + 16f * lens).dp.toPx()
            val thumbH = (24f + 12f * lens).dp.toPx()
            val pad = 2.dp.toPx()
            val c0 = pad + 19.dp.toPx()
            val c1 = w - pad - 19.dp.toPx()
            val cx = (c0 + (c1 - c0) * vis).coerceIn(thumbW / 2f, w - thumbW / 2f)
            val tl = Offset(cx - thumbW / 2f, cy - thumbH / 2f)
            val ts = Size(thumbW, thumbH)

            glassThumb(tl, ts, lens)

            // علامة داخل المقبض: ✓ عند التفعيل و✕ عند التعطيل، تتبادلان بتلاشٍ أثناء السحب
            run {
                val ia = (1f - lens * 1.6f).coerceIn(0f, 1f)
                if (ia > 0.01f) {
                    val u = 4.6.dp.toPx()
                    val st = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val okC = Color(0xFF1FA84A).copy(alpha = ia * p)
                    val noC = Color(0xFF8E8E93).copy(alpha = ia * (1f - p))
                    if (p > 0.02f) drawPath(
                        Path().apply {
                            moveTo(cx - u, cy + 0.1f * u); lineTo(cx - u * 0.3f, cy + u * 0.75f); lineTo(cx + u, cy - u * 0.7f)
                        }, okC, style = st
                    )
                    if (p < 0.98f) {
                        val k = u * 0.85f
                        drawPath(Path().apply { moveTo(cx - k, cy - k); lineTo(cx + k, cy + k) }, noC, style = st)
                        drawPath(Path().apply { moveTo(cx + k, cy - k); lineTo(cx - k, cy + k) }, noC, style = st)
                    }
                }
            }

            if (shader != null && RefractShader.enabled && lens > 0.02f) {
                val left = tl.x.roundToInt()
                val topPx = tl.y.roundToInt()
                val sz = androidx.compose.ui.unit.IntSize(thumbW.roundToInt().coerceAtLeast(1), thumbH.roundToInt().coerceAtLeast(1))
                lensLayer.renderEffect = RefractShader.effect(
                    shader, sz.width.toFloat(), sz.height.toFloat(), thumbH / 2f,
                    thumbH * 0.20f, 5.dp.toPx(), Light.lx, Light.ly
                )
                lensLayer.record(size = sz) {
                    drawRect(trackCol)
                    androidx.compose.ui.graphics.drawscope.withTransform({
                        translate(-left.toFloat(), -topPx.toFloat())
                        scale(1.35f, 1.35f, Offset(cx, cy))
                    }) { drawLayer(trackLayer) }
                }
                lensLayer.topLeft = IntOffset(left, topPx)
                lensLayer.alpha = lens.coerceIn(0f, 1f)
                drawLayer(lensLayer)
            }
        }
    }
}

/** تأثير «Liquid Glass Effect»: تشويه موجي للمحتوى/الخلفية داخل العنصر (مكافئ feTurbulence + feDisplacementMap). Android 13+ فقط. */
object DisplaceShader {
    const val SRC = """
uniform shader content;
uniform float2 size;
uniform float amount;
half4 main(float2 fc) {
    float2 uv = fc / size;
    float nx = sin(uv.y * 14.0 + uv.x * 5.0) * cos(uv.x * 9.0 - uv.y * 3.0);
    float ny = cos(uv.x * 12.0 - uv.y * 4.0) * sin(uv.y * 8.0 + uv.x * 6.0);
    return content.eval(fc + float2(nx, ny) * amount);
}
"""
}

fun Modifier.liquidDisplace(amountDp: Float = 3f): Modifier = composed {
    if (Build.VERSION.SDK_INT < 33) return@composed this
    val shader = remember { runCatching { android.graphics.RuntimeShader(DisplaceShader.SRC) }.getOrNull() }
    if (shader == null) this else this.graphicsLayer {
        runCatching {
            shader.setFloatUniform("size", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
            shader.setFloatUniform("amount", amountDp * density)
            renderEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        }
    }
}

