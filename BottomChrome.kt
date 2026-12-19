package com.tmusic.app

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Liquid Glass كما كان في نسختك القديمة تماماً (نفس الدوال: backdropBehind + glass + dispersionRimX):
 * زجاج شفاف ينكسر عند حوافه ويُظهر ما خلفه، مع لمعة حافة تتبع ميلان الهاتف وتشتت لوني.
 * الشكل والأبعاد كما هي. على Android 13+ انكسار حقيقي، وعلى 12 تمويه، وفي الأقدم زجاج كثيف.
 * dim: تعتيم خفيف اختياري (المشغّل المصغّر كان بتعتيم 0.22).
 */
fun Modifier.cleanBar(corner: Dp = 32.dp, dim: Float = 0f): Modifier {
    val shape = RoundedCornerShape(corner)
    return this
        .clip(shape)
        .backdropBehind(shape)
        .barBase(dim)
        .glass(shape, strength = 1.3f)
        .dispersionRimX(corner)
}

/** قاعدة معتمة فقط حيث لا يتوفر التمويه (أقدم من Android 12)، وتعتيم اختياري خفيف. */
private fun Modifier.barBase(dim: Float): Modifier = drawBehind {
    if (BackdropHolder.bd == null || Build.VERSION.SDK_INT < 31) drawRect(TM.Ink)
    if (dim > 0f) drawRect(Color.Black.copy(alpha = dim))
}

private fun tabIcon(tab: Int) = when (tab) {
    2 -> Icons.Rounded.LibraryMusic; 3 -> Icons.Rounded.Download; 4 -> Icons.Rounded.Settings; 1 -> Icons.Rounded.Search; else -> Icons.Rounded.Home
}

/**
 * الشريط السفلي كما في تطبيق المرجع:
 * - الحالة الكاملة: المشغّل المصغّر فوق شريط الأقسام.
 * - عند النزول في القائمة (collapsed): يتحول إلى زر دائري للقسم الحالي + المشغّل المصغّر بجانبه فقط.
 *   عند الصعود (أو لمس الدائرة) تعود الأقسام.
 */
@Composable
fun TMBottomChrome(
    song: Song?, ui: PlayerUi, tab: Int, dl: Int, collapsed: Boolean, insets: Boolean,
    onTab: (Int) -> Unit, onExpand: () -> Unit, onOpen: () -> Unit
) {
    AnimatedContent(
        targetState = collapsed,
        modifier = Modifier.fillMaxWidth().then(if (insets) Modifier.navigationBarsPadding() else Modifier),
        transitionSpec = {
            (fadeIn(tween(240, delayMillis = 60)) + scaleIn(spring(0.85f, 420f), initialScale = 0.9f)) togetherWith
                (fadeOut(tween(120)) + scaleOut(tween(140), targetScale = 0.92f))
        },
        label = "chrome"
    ) { c ->
        if (!c) {
            Column(Modifier.enterFromBottom(0L, 120f)) {
                if (song != null) TMMiniBar(song, ui, compact = false, onOpen = onOpen)
                TMNavBar(tab, dl, onTab)
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(58.dp).cleanBar(29.dp).lensPress(1.08f, onExpand), Alignment.Center) {
                    Icon(tabIcon(tab), "الأقسام", Modifier.size(26.dp), tint = TM.Blue)
                }
                if (song != null) Box(Modifier.weight(1f)) { TMMiniBar(song, ui, compact = true, onOpen = onOpen, pad = false) }
            }
        }
    }
}

@Composable
fun TMNavBar(tab: Int, dl: Int, onTab: (Int) -> Unit) {
    val items = listOf(
        Triple("الرئيسية", Icons.Rounded.Home, 0), Triple("مكتبتي", Icons.Rounded.LibraryMusic, 2),
        Triple("التنزيلات", Icons.Rounded.Download, 3), Triple("الإعدادات", Icons.Rounded.Settings, 4)
    )
    val haptic = LocalHapticFeedback.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).height(64.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().cleanBar(32.dp)) {
                val inner = 6.dp
                val slotW = (maxWidth - inner * 2) / items.size
                val sel = items.indexOfFirst { it.third == tab }
                val x by animateDpAsState(slotW * sel.coerceAtLeast(0), spring(0.8f, 380f), label = "nav-x")
                if (sel >= 0) Box(
                    Modifier.offset(x = inner + x, y = inner).size(slotW, maxHeight - inner * 2)
                        .clip(RoundedCornerShape(26.dp)).background(TM.Blue.copy(alpha = 0.22f))
                        .glass(RoundedCornerShape(26.dp), tint = TM.Text, strength = 1.8f).dispersionRimX(26.dp)
                )
                Row(Modifier.fillMaxSize().padding(horizontal = inner)) {
                    items.forEach { (label, icon, id) ->
                        val on = id == tab
                        val tint by animateFloatAsState(if (on) 1f else 0f, tween(200), label = "nav-tint")
                        Box(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(26.dp))
                                .clickable(remember { MutableInteractionSource() }, null) {
                                    if (!on) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTab(id)
                                },
                            Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box {
                                    Icon(icon, label, Modifier.size(24.dp), tint = androidx.compose.ui.graphics.lerp(TM.Text.copy(alpha = 0.72f), TM.Blue, tint))
                                    if (id == 3 && dl > 0) Box(
                                        Modifier.align(Alignment.TopEnd).offset(8.dp, (-5).dp).size(16.dp).clip(CircleShape).background(Color(0xFFFF453A)),
                                        Alignment.Center
                                    ) { Text("$dl", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White) }
                                }
                                Text(
                                    label, fontSize = 11.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1,
                                    color = androidx.compose.ui.graphics.lerp(TM.Text.copy(alpha = 0.72f), TM.Blue, tint)
                                )
                            }
                        }
                    }
                }
            }
            // البحث: دائرة مستقلة بنفس السطح
            Box(
                Modifier.size(64.dp).cleanBar(32.dp)
                    .clickable(remember { MutableInteractionSource() }, null) { onTab(1) },
                Alignment.Center
            ) {
                if (tab == 1) Box(Modifier.size(52.dp).clip(CircleShape).background(TM.Blue.copy(alpha = 0.22f)).glass(CircleShape, tint = TM.Text, strength = 1.8f).dispersionRimX(26.dp))
                Icon(Icons.Rounded.Search, "البحث", Modifier.size(26.dp), tint = if (tab == 1) TM.Blue else TM.Text.copy(alpha = 0.78f))
            }
        }
    }
}

/**
 * المشغّل المصغّر. الكامل: السابق · تشغيل/إيقاف (حلقة تقدّم) · التالي · ✕ للإغلاق.
 * المضغوط (بجانب الدائرة): السابق · تشغيل/إيقاف · التالي (بدون ✕).
 */
@Composable
fun TMMiniBar(song: Song, ui: PlayerUi, compact: Boolean, onOpen: () -> Unit, pad: Boolean = true) {
    val progress by animateFloatAsState(
        if (ui.duration > 0) (ui.position.toFloat() / ui.duration).coerceIn(0f, 1f) else 0f,
        tween(260, easing = LinearEasing), label = "mini-progress"
    )
    Box(
        Modifier.fillMaxWidth().then(if (pad) Modifier.padding(horizontal = 14.dp, vertical = 4.dp) else Modifier).cleanBar(32.dp, dim = 0.22f)
    ) {
        Row(Modifier.padding(start = 9.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            // الغلاف والاسم: ضغط = فتح، سحب أفقي = تالي/سابق (منفصلة عن الأزرار فلا تتداخل)
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(26.dp))
                    .pointerInput(Unit) {
                        var dx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dx = 0f },
                            onDragEnd = { if (dx < -90f) ui.next() else if (dx > 90f) ui.previous() },
                            onHorizontalDrag = { _, d -> dx += d }
                        )
                    }
                    .clickable(remember { MutableInteractionSource() }, null, onClick = onOpen),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedContent(
                    targetState = song,
                    transitionSpec = { (fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.7f)) togetherWith (fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.7f)) },
                    label = "mini-cover"
                ) { sg -> Cover(sg, Modifier.size(44.dp), 22.dp) }
                Spacer(Modifier.width(10.dp))
                AnimatedContent(
                    targetState = song, modifier = Modifier.weight(1f),
                    transitionSpec = { (slideInVertically(tween(320)) { it / 2 } + fadeIn(tween(320))) togetherWith (slideOutVertically(tween(240)) { -it / 2 } + fadeOut(tween(180))) },
                    label = "mini-title"
                ) { sg ->
                    Column {
                        Text(sg.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(sg.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, color = TM.Text.copy(alpha = 0.68f))
                    }
                }
            }
            Box(Modifier.size(36.dp).lensPress(1.12f, ui::previous), Alignment.Center) { Icon(Icons.Rounded.SkipPrevious, null, Modifier.size(24.dp)) }
            Box(Modifier.size(46.dp).lensPress(1.1f, ui::togglePlay), Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 2.5.dp.toPx()
                    drawCircle(Color.White.copy(alpha = 0.14f), radius = size.minDimension / 2f - sw / 2f, style = Stroke(sw))
                    drawArc(
                        Color.White, -90f, 360f * progress, false,
                        topLeft = Offset(sw / 2f, sw / 2f), size = Size(size.width - sw, size.height - sw),
                        style = Stroke(sw, cap = StrokeCap.Round)
                    )
                }
                Box(Modifier.size(36.dp).clip(CircleShape).background(Color.White), Alignment.Center) {
                    AnimatedContent(
                        targetState = ui.isPlaying,
                        transitionSpec = { (scaleIn(spring(0.55f, 500f)) + fadeIn(tween(150))) togetherWith (scaleOut(tween(120)) + fadeOut(tween(120))) },
                        label = "mini-playpause"
                    ) { pl -> IosPlayPause(pl, 22.dp, Color(0xFF111114)) }
                }
            }
            Box(Modifier.size(36.dp).lensPress(1.12f, ui::next), Alignment.Center) { Icon(Icons.Rounded.SkipNext, null, Modifier.size(24.dp)) }
            if (!compact) Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).lensPress(1.12f, ui::closeMini),
                Alignment.Center
            ) { Icon(Icons.Rounded.Close, "إغلاق", Modifier.size(17.dp)) }
        }
    }
}
