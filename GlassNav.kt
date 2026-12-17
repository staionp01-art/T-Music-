package com.tmusic.app

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * شريط تنقل «زجاج حقيقي» مستقل (لا يعتمد على أي ملف آخر في المشروع):
 *  - دائرة بحث منفصلة بجانب كبسولة الأقسام، تلتحم بها بعنق سائل عند التنقل ثم تنفصل.
 *  - عدسة مكبّرة حقيقية: الأيقونات تُرسم مرة ثانية مكبّرة داخل العدسة (نفس الجودة)، وتتمطط كقطرة ماء.
 *  - تشتت لوني + ضوء حافة على الكبسولة والدائرة والعدسة (كل الإصدارات).
 *  - Android 13+: انكسار وتمويه حقيقيان للمحتوى خلف الشريط عبر AGSL. الأقدم: زجاج كثيف.
 */

class GlassNavItem(val label: String, val icon: ImageVector)

/** حالة مشتركة بين المحتوى (الذي يُكسَر خلف الزجاج) والشريط نفسه. */
@Stable
class GlassHost {
    var origin by mutableStateOf(Offset.Zero)
    var pill by mutableStateOf(Rect.Zero)
    var circ by mutableStateOf(Rect.Zero)
    val pull = Animatable(0f)
    var gapPx = 0f
    var dir = 1f
    var density = 3f
    var shaderCache: Any? = null
    @Volatile var agslOk = true

    val refracts: Boolean get() = Build.VERSION.SDK_INT >= 33 && agslOk

    fun effect(): RenderEffect? {
        if (!refracts || pill.width < 2f || circ.width < 2f) return null
        return GlassAgsl.build(this)
    }
}

@Composable
fun rememberGlassHost(): GlassHost = remember { GlassHost() }

/** يُطبَّق على حاوية المحتوى (دون الشريط): يرسم الانكسار والتمويه داخل شكل الزجاج فقط. */
fun Modifier.glassBackdrop(host: GlassHost): Modifier =
    if (Build.VERSION.SDK_INT >= 33) {
        this.onGloballyPositioned { host.origin = it.positionInRoot() }
            .graphicsLayer { renderEffect = host.effect() }
    } else this

@RequiresApi(33)
private object GlassAgsl {
    private const val SRC = """
uniform shader content;
uniform float4 pill;
uniform float4 circ;
uniform float radius;
uniform float bevel;
uniform float strength;
uniform float blur;

float sdRR(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r, r);
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0, 0.0))) - r;
}

half4 main(float2 fc) {
    float2 pc = float2((pill.x + pill.z) * 0.5, (pill.y + pill.w) * 0.5);
    float2 ph = float2((pill.z - pill.x) * 0.5, (pill.w - pill.y) * 0.5);
    float2 cc = float2((circ.x + circ.z) * 0.5, (circ.y + circ.w) * 0.5);
    float2 ch = float2((circ.z - circ.x) * 0.5, (circ.w - circ.y) * 0.5);
    float dP = sdRR(fc - pc, ph, radius);
    float dC = sdRR(fc - cc, ch, radius);
    float d = min(dP, dC);
    if (d > 0.0) { return content.eval(fc); }
    float2 c = pc;
    float2 hs = ph;
    if (dC < dP) { c = cc; hs = ch; }
    float2 p = fc - c;
    float inside = -d;
    float e = 1.0;
    float2 g = float2(
        sdRR(p + float2(e, 0.0), hs, radius) - sdRR(p - float2(e, 0.0), hs, radius),
        sdRR(p + float2(0.0, e), hs, radius) - sdRR(p - float2(0.0, e), hs, radius));
    float2 n = g / (length(g) + 0.0001);
    float t = clamp(1.0 - inside / bevel, 0.0, 1.0);
    float k = t * t;
    float2 off = -n * k * strength;
    half3 sum = half3(0.0, 0.0, 0.0);
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            float2 o = float2(float(x), float(y)) * blur;
            half4 a = content.eval(fc + off + o);
            half4 b = content.eval(fc + off * 1.18 + o);
            half4 cl = content.eval(fc + off * 1.36 + o);
            sum += half3(a.r, b.g, cl.b);
        }
    }
    half3 col = sum / 9.0;
    return half4(col, 1.0);
}
"""

    fun build(h: GlassHost): RenderEffect? {
        val s = (h.shaderCache as? android.graphics.RuntimeShader)
            ?: runCatching { android.graphics.RuntimeShader(SRC) }.getOrNull()?.also { h.shaderCache = it }
            ?: run { h.agslOk = false; return null }
        return runCatching {
            val o = h.origin
            val shift = h.pull.value * h.gapPx * h.dir
            s.setFloatUniform("pill", h.pill.left - o.x, h.pill.top - o.y, h.pill.right - o.x, h.pill.bottom - o.y)
            val c = h.circ
            s.setFloatUniform("circ", c.left - o.x + shift, c.top - o.y, c.right - o.x + shift, c.bottom - o.y)
            s.setFloatUniform("radius", c.height / 2f)
            s.setFloatUniform("bevel", 16f * h.density)
            s.setFloatUniform("strength", 9f * h.density)
            s.setFloatUniform("blur", 3.2f * h.density)
            android.graphics.RenderEffect.createRuntimeShaderEffect(s, "content").asComposeRenderEffect()
        }.getOrNull()
    }
}

/** هندسة الشريط بالبكسل. ترتيب العرض دائمًا من اليسار إلى اليمين، والدائرة (آخر عنصر) في طرف واحد. */
private class GnGeo(val n: Int, val w: Float, val h: Float, val gap: Float, val circleFirst: Boolean) {
    val r = h / 2f
    val pillW = (w - h - gap).coerceAtLeast(h)
    val pillX = if (circleFirst) h + gap else 0f
    val circleX = if (circleFirst) 0f else pillW + gap
    val slotW = pillW / (n - 1)
    val dir = if (circleFirst) 1f else -1f
    val circleD = if (circleFirst) 0 else n - 1
    val centers = FloatArray(n) { d ->
        if (d == circleD) circleX + r
        else pillX + ((if (circleFirst) d - 1 else d) + 0.5f) * slotW
    }
    val widths = FloatArray(n) { d -> if (d == circleD) h else slotW }

    private fun seg(q: Float): Int = q.toInt().coerceIn(0, n - 2)

    fun centerAt(p: Float): Float {
        val q = p.coerceIn(0f, (n - 1).toFloat()); val i = seg(q); val f = q - i
        return centers[i] + (centers[i + 1] - centers[i]) * f
    }

    fun widthAt(p: Float): Float {
        val q = p.coerceIn(0f, (n - 1).toFloat()); val i = seg(q); val f = q - i
        return widths[i] + (widths[i + 1] - widths[i]) * f
    }

    fun fracOf(x: Float): Float {
        if (x <= centers[0]) return 0f
        if (x >= centers[n - 1]) return (n - 1).toFloat()
        for (i in 0 until n - 1) {
            if (x <= centers[i + 1]) return i + (x - centers[i]) / (centers[i + 1] - centers[i])
        }
        return (n - 1).toFloat()
    }
}

private class GnLens(
    val path: Path, val cx: Float, val cy: Float, val lw: Float, val lh: Float,
    val p: Float, val mv: Float
)

/** عنق «الكرة السائلة» بين دائرتين؛ v = قوة الالتحام. */
private fun gnNeck(c1: Offset, r1: Float, c2: Offset, r2: Float, v: Float): Path? {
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

private val GnFringe = listOf(Color(0xFFFF4D6D), Color(0xFF5CFF9D), Color(0xFF4DA3FF))

/** جسم زجاجي: تدرّج + ضوء حافة + تشتت لوني (ثلاث حلقات رفيعة). مع انكسار حقيقي يكون التدرّج خفيفًا جدًا. */
private fun Modifier.gnBody(corner: Dp, refracts: Boolean): Modifier = drawBehind {
    val cr = CornerRadius(corner.toPx())
    if (refracts) {
        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.04f))), cornerRadius = cr)
    } else {
        drawRoundRect(Color(0xFF17171F).copy(alpha = 0.94f), cornerRadius = cr)
        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.02f))), cornerRadius = cr)
    }
    drawRoundRect(
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.22f)),
            start = Offset(0f, 0f), end = Offset(size.width, size.height)
        ),
        cornerRadius = cr, style = Stroke(1.2.dp.toPx())
    )
    GnFringe.forEachIndexed { i, c ->
        val inset = (0.6f + i * 0.9f).dp.toPx()
        drawRoundRect(
            color = c, topLeft = Offset(inset, inset),
            size = Size(size.width - 2f * inset, size.height - 2f * inset),
            cornerRadius = CornerRadius((cr.x - inset).coerceAtLeast(0f)),
            style = Stroke(1.1.dp.toPx()), alpha = 0.22f, blendMode = BlendMode.Plus
        )
    }
}

@Composable
private fun GnSlots(
    geo: GnGeo, n: Int, rtl: Boolean, items: List<GlassNavItem>, colors: List<Color>,
    pulses: List<Animatable<Float, *>>, host: GlassHost, shownIdx: Int, onTap: ((Int) -> Unit)?
) {
    val density = LocalDensity.current
    val slotDp = with(density) { geo.slotW.toDp() }
    val gapDp = with(density) { geo.gap.toDp() }
    Row(Modifier.fillMaxSize()) {
        for (d in 0 until n) {
            val item = items[if (rtl) n - 1 - d else d]
            val isCircle = d == geo.circleD
            val src = remember { MutableInteractionSource() }
            Column(
                Modifier.width(if (isCircle) 66.dp else slotDp).fillMaxHeight()
                    .graphicsLayer { if (isCircle) translationX = host.pull.value * host.gapPx * host.dir }
                    .then(
                        if (onTap != null) Modifier.clip(RoundedCornerShape(28.dp)).clickable(interactionSource = src, indication = null) { onTap(d) }
                        else Modifier
                    ),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Icon(item.icon, null, Modifier.size(if (isCircle) 27.dp else 25.dp).graphicsLayer {
                    val pv = pulses[d].value
                    val s = sin(PI * pv).toFloat()
                    val wob = sin(2.0 * PI * pv).toFloat() * (1f - pv)
                    scaleX = 1f + 0.18f * s; scaleY = 1f + 0.18f * s; rotationZ = 8f * wob
                }, tint = colors[d])
                if (!isCircle) {
                    Spacer(Modifier.height(3.dp))
                    Text(item.label, fontSize = 11.sp, fontWeight = if (shownIdx == d) FontWeight.SemiBold else FontWeight.Medium, color = colors[d], maxLines = 1)
                }
            }
            if (d == (if (rtl) 0 else n - 2)) Spacer(Modifier.width(gapDp))
        }
    }
}

/** آخر عنصر في القائمة = دائرة البحث المنفصلة؛ البقية في الكبسولة. */
@Composable
fun GlassNavBar(
    host: GlassHost, items: List<GlassNavItem>, selected: Int, onSelect: (Int) -> Unit,
    accent: Color = Color(0xFF9C6BFF)
) {
    val n = items.size
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // في العربية يُعكس الترتيب فتظهر دائرة البحث في أقصى اليسار
    val selDisp = (if (rtl) n - 1 - selected else selected).coerceIn(0, n - 1)
    val circleD = if (rtl) 0 else n - 1

    val dragState = remember { mutableStateOf<Float?>(null) }
    val held = remember { derivedStateOf { dragState.value != null } }
    val settled = animateFloatAsState(selDisp.toFloat(), spring(dampingRatio = 0.72f, stiffness = 320f), label = "gn-pos")
    val swell = animateFloatAsState(if (held.value) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "gn-swell")
    val shown = remember(selDisp) { derivedStateOf { dragState.value?.let { Math.round(it).coerceIn(0, n - 1) } ?: selDisp } }
    val colors = List(n) { d ->
        animateColorAsState(if (shown.value == d) accent else Color.White.copy(alpha = 0.92f), tween(220), label = "gn-c").value
    }

    // التحام الدائرة بالكبسولة عند الانتقال من/إلى البحث ثم انفصالها بنابض مرتد
    val prevSel = remember { intArrayOf(selDisp) }
    LaunchedEffect(selDisp) {
        val was = prevSel[0]
        prevSel[0] = selDisp
        if (was != selDisp && (selDisp == circleD || was == circleD)) {
            host.pull.snapTo(0f)
            host.pull.animateTo(1f, tween(140))
            host.pull.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 150f))
        }
    }
    val pulses = remember(n) { List(n) { Animatable(0f) } }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(selDisp, tick) {
        val a = pulses[selDisp]
        a.snapTo(0f)
        a.animateTo(1f, tween(620, easing = LinearEasing))
    }

    val haptic = LocalHapticFeedback.current
    val goTab by rememberUpdatedState(onSelect)
    val density = LocalDensity.current
    val refracts = host.refracts

    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(66.dp)) {
                val geo = remember(maxWidth, n, rtl) { with(density) { GnGeo(n, maxWidth.toPx(), 66.dp.toPx(), 10.dp.toPx(), rtl) } }
                val pillWdp = with(density) { geo.pillW.toDp() }

                fun DrawScope.lensNow(): GnLens {
                    val p = (dragState.value ?: settled.value).coerceIn(0f, (n - 1).toFloat())
                    val sw = swell.value
                    val mv = abs(selDisp - p).coerceAtMost(1.5f)
                    val wgt = if (geo.circleD == n - 1) (p - (n - 2)).coerceIn(0f, 1f) else (1f - p).coerceIn(0f, 1f)
                    val cx = geo.centerAt(p) + geo.dir * host.pull.value * geo.gap * wgt
                    val lw = (geo.widthAt(p) - 8.dp.toPx()) * (1f + 0.30f * mv + 0.10f * sw)
                    val lh = (size.height - 10.dp.toPx()) * (1f - 0.08f * mv + 0.14f * sw)
                    val cy = size.height / 2f
                    val rad = minOf(lw, lh) / 2f
                    val path = Path().apply {
                        addRoundRect(RoundRect(cx - lw / 2f, cy - lh / 2f, cx + lw / 2f, cy + lh / 2f, rad, rad))
                    }
                    return GnLens(path, cx, cy, lw, lh, p, mv)
                }

                Box(
                    Modifier.fillMaxSize()
                        .onGloballyPositioned {
                            val r = it.boundsInRoot()
                            host.gapPx = geo.gap; host.dir = geo.dir; host.density = density.density
                            host.pill = Rect(r.left + geo.pillX, r.top, r.left + geo.pillX + geo.pillW, r.bottom)
                            host.circ = Rect(r.left + geo.circleX, r.top, r.left + geo.circleX + geo.h, r.bottom)
                        }
                        .pointerInput(geo, rtl) {
                            var last = -1
                            detectDragGestures(
                                onDragStart = { o -> val f = geo.fracOf(o.x); dragState.value = f; last = Math.round(f) },
                                onDrag = { c, _ ->
                                    c.consume()
                                    val f = geo.fracOf(c.position.x); dragState.value = f
                                    if (Math.round(f) != last) { last = Math.round(f); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                },
                                onDragEnd = {
                                    dragState.value?.let { goTab(if (rtl) n - 1 - Math.round(it).coerceIn(0, n - 1) else Math.round(it).coerceIn(0, n - 1)) }
                                    dragState.value = null
                                },
                                onDragCancel = { dragState.value = null }
                            )
                        }
                ) {
                    // 1) كبسولة الأقسام
                    Box(Modifier.offset { IntOffset(geo.pillX.roundToInt(), 0) }.width(pillWdp).fillMaxHeight().gnBody(33.dp, refracts))
                    // 2) دائرة البحث وحدها
                    Box(
                        Modifier.offset { IntOffset((geo.circleX + geo.dir * host.pull.value * geo.gap).roundToInt(), 0) }
                            .size(66.dp).gnBody(33.dp, refracts)
                    )
                    // 3) الأيقونات العادية مع فجوة تحت العدسة
                    Box(Modifier.fillMaxSize().drawWithContent {
                        val l = lensNow()
                        clipPath(l.path, ClipOp.Difference) { this@drawWithContent.drawContent() }
                    }) {
                        GnSlots(geo, n, rtl, items, colors, pulses, host, shown.value) { d ->
                            tick++; onSelect(if (rtl) n - 1 - d else d)
                        }
                    }
                    // 4) العنق السائل + جسم العدسة
                    Box(Modifier.fillMaxSize().drawBehind {
                        val l = lensNow()
                        val v = (0.55f * host.pull.value).coerceIn(0f, 0.6f)
                        if (v > 0.02f) {
                            val cyy = size.height / 2f
                            val cc = geo.circleX + geo.r + geo.dir * host.pull.value * geo.gap
                            val pc = if (rtl) geo.pillX + geo.r else geo.pillX + geo.pillW - geo.r
                            val a = if (rtl) Offset(cc, cyy) else Offset(pc, cyy)
                            val b = if (rtl) Offset(pc, cyy) else Offset(cc, cyy)
                            gnNeck(a, geo.r, b, geo.r, v)?.let { drawPath(it, Color(0xFF1E1E28).copy(alpha = 0.92f)) }
                        }
                        clipPath(l.path) {
                            drawRect(
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.05f)),
                                    startY = l.cy - l.lh / 2f, endY = l.cy + l.lh / 2f
                                )
                            )
                        }
                    })
                    // 5) الأيقونات المكبّرة داخل العدسة (رسم ثانٍ بنفس الجودة وليس تمديدًا)
                    Box(
                        Modifier.fillMaxSize().clearAndSetSemantics { }.drawWithContent {
                            val l = lensNow()
                            val mag = 1.13f + 0.10f * swell.value
                            clipPath(l.path) {
                                withTransform({ scale(mag, mag, Offset(l.cx, l.cy)) }) { this@drawWithContent.drawContent() }
                            }
                        }
                    ) {
                        GnSlots(geo, n, rtl, items, colors, pulses, host, shown.value, null)
                    }
                    // 6) حواف العدسة + الخط السفلي المتحرك
                    Box(Modifier.fillMaxSize().drawBehind {
                        val l = lensNow()
                        val sw = swell.value
                        val hw = l.lw / 2f; val hh = l.lh / 2f
                        val ux = -0.47f; val uy = -0.88f
                        val ext = abs(ux) * hw + abs(uy) * hh
                        drawPath(
                            l.path,
                            Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.75f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.30f)),
                                start = Offset(l.cx + ux * ext, l.cy + uy * ext), end = Offset(l.cx - ux * ext, l.cy - uy * ext)
                            ),
                            style = Stroke(1.4.dp.toPx())
                        )
                        drawPath(
                            l.path,
                            Brush.sweepGradient(
                                listOf(Color(0xFF64D2FF), Color(0xFFFF7AD9), Color(0xFFFFE066), Color(0xFF64D2FF)),
                                center = Offset(l.cx, l.cy)
                            ),
                            alpha = 0.18f + 0.55f * sw, style = Stroke(1.6.dp.toPx())
                        )
                        GnFringe.forEachIndexed { i, c ->
                            val inset = (1.0f + i * 1.0f).dp.toPx()
                            drawRoundRect(
                                color = c,
                                topLeft = Offset(l.cx - l.lw / 2f + inset, l.cy - l.lh / 2f + inset),
                                size = Size((l.lw - 2f * inset).coerceAtLeast(1f), (l.lh - 2f * inset).coerceAtLeast(1f)),
                                cornerRadius = CornerRadius((minOf(l.lw, l.lh) / 2f - inset).coerceAtLeast(0f)),
                                style = Stroke(1.dp.toPx()), alpha = 0.20f + 0.25f * sw, blendMode = BlendMode.Plus
                            )
                        }
                        val lwid = geo.widthAt(l.p) * (0.30f + 0.20f * l.mv + 0.10f * sw)
                        val ly = size.height - 4.dp.toPx()
                        drawRoundRect(accent, Offset(l.cx - lwid / 2f, ly - 1.5.dp.toPx()), Size(lwid, 3.dp.toPx()), CornerRadius(1.5.dp.toPx()))
                        val travel = if (selDisp > l.p) 1f else -1f
                        for (j in 1..3) {
                            val al = (l.mv * (1.2f - j * 0.3f)).coerceIn(0f, 1f)
                            if (al > 0.02f) drawCircle(
                                accent.copy(alpha = al), (2.6f - j * 0.5f).dp.toPx(),
                                Offset(l.cx - travel * (lwid / 2f + j * 9.dp.toPx()), ly)
                            )
                        }
                    })
                }
            }
        }
    }
}
