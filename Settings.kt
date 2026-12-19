package com.tmusic.app

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.draw.drawBehind
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** إعدادات التطبيق العامة (تُحفظ في SharedPreferences وتُقرأ فورًا من أي شاشة). */
object AppPrefs {
    private var prefs: SharedPreferences? = null
    private var inited = false

    /** سرعة التشغيل: 0.5 .. 2.0 */
    var speed by mutableFloatStateOf(1f)
    /** إبقاء طبقة الصوت ثابتة عند تغيير السرعة (بدون «صوت سنجاب»). */
    var keepPitch by mutableStateOf(true)
    /** جودة بثّ أغاني الإنترنت: true = عالية، false = منخفضة لتوفير الباقة. */
    var streamHigh by mutableStateOf(true)
    var introSound by mutableStateOf(true)
    var logoTilt by mutableStateOf(true)
    var keepOn by mutableStateOf(false)
    /** التبويب الذي يفتح عليه التطبيق (0 الرئيسية .. 3 التنزيلات). */
    var startTab by mutableIntStateOf(0)
    var autoUpdate by mutableStateOf(true)
    /** جلب الكلمات تلقائيًا (LRCLIB) عند فتح أغنية بلا كلمات. */
    var autoLyrics by mutableStateOf(true)
    /** تشغيل تلقائي عند توصيل سماعات سلكية أو بلوتوث أو USB. */
    var autoPlayOnConnect by mutableStateOf(true)
    var skipSilence by mutableStateOf(false)
    var seekStyle by androidx.compose.runtime.mutableIntStateOf(1)
    var xmas by androidx.compose.runtime.mutableStateOf(true)
    fun updateXmas(v: Boolean) { xmas = v; prefs?.edit()?.putBoolean("xmas", v)?.apply() }
    fun updateSeekStyle(v: Int) { seekStyle = v; prefs?.edit()?.putInt("seek_style", v)?.apply() }
    var onSkipSilence: ((Boolean) -> Unit)? = null

    fun init(ctx: Context) {
        if (inited) return
        inited = true
        val p = ctx.applicationContext.getSharedPreferences("tm_settings", Context.MODE_PRIVATE)
        prefs = p
        speed = p.getFloat("speed", 1f).coerceIn(0.5f, 3f)
        keepPitch = p.getBoolean("pitch", true)
        streamHigh = p.getBoolean("stream_high", true)
        introSound = p.getBoolean("intro_sound", true)
        logoTilt = p.getBoolean("logo_tilt", true)
        keepOn = p.getBoolean("keep_on", false)
        startTab = p.getInt("start_tab", 0).coerceIn(0, 4)
        autoUpdate = p.getBoolean("auto_update", true)
        autoLyrics = p.getBoolean("auto_lyrics", true)
        autoPlayOnConnect = p.getBoolean("auto_play_connect", true)
        skipSilence = p.getBoolean("skip_silence", false)
        seekStyle = p.getInt("seek_style", 1)
        xmas = p.getBoolean("xmas", true)
    }

    fun updateSpeed(v: Float) { speed = v; prefs?.edit()?.putFloat("speed", v)?.apply(); activeUi?.applySpeed() }
    fun updateKeepPitch(v: Boolean) { keepPitch = v; prefs?.edit()?.putBoolean("pitch", v)?.apply(); activeUi?.applySpeed() }
    fun updateStreamHigh(v: Boolean) { streamHigh = v; prefs?.edit()?.putBoolean("stream_high", v)?.apply() }
    fun updateIntroSound(v: Boolean) { introSound = v; prefs?.edit()?.putBoolean("intro_sound", v)?.apply() }
    fun updateLogoTilt(v: Boolean) { logoTilt = v; prefs?.edit()?.putBoolean("logo_tilt", v)?.apply() }
    fun updateKeepOn(v: Boolean) { keepOn = v; prefs?.edit()?.putBoolean("keep_on", v)?.apply() }
    fun updateStartTab(v: Int) { startTab = v; prefs?.edit()?.putInt("start_tab", v)?.apply() }
    fun updateAutoLyrics(v: Boolean) { autoLyrics = v; prefs?.edit()?.putBoolean("auto_lyrics", v)?.apply() }
    fun updateAutoPlayOnConnect(v: Boolean) { autoPlayOnConnect = v; prefs?.edit()?.putBoolean("auto_play_connect", v)?.apply() }
    fun updateSkipSilence(v: Boolean) { skipSilence = v; prefs?.edit()?.putBoolean("skip_silence", v)?.apply(); onSkipSilence?.invoke(v) }
    fun updateAutoUpdate(v: Boolean) { autoUpdate = v; prefs?.edit()?.putBoolean("auto_update", v)?.apply() }

    fun speedLabel(v: Float = speed): String = v.toString().removeSuffix(".0") + "×"
}

/** مؤقّت النوم: يوقف التشغيل بعد عدد من الدقائق. */
object SleepTimer {
    var endAt by mutableLongStateOf(0L)
        private set
    private val handler = Handler(Looper.getMainLooper())
    private val fire = Runnable { activeUi?.controller?.pause(); endAt = 0L }

    fun start(minutes: Int) {
        handler.removeCallbacks(fire)
        endAt = System.currentTimeMillis() + minutes * 60_000L
        handler.postDelayed(fire, minutes * 60_000L)
    }

    fun cancel() { handler.removeCallbacks(fire); endAt = 0L }
}

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)

@Composable
private fun SpeedChips() {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SPEEDS.forEach { v ->
            FilterChip(AppPrefs.speed == v, { AppPrefs.updateSpeed(v) }, label = { Text(AppPrefs.speedLabel(v)) })
        }
    }
}

/** نافذة سريعة لاختيار السرعة من شاشة التشغيل. */
@Composable
fun SpeedDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose, containerColor = TM.Surface,
        title = { Text("سرعة التشغيل") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SpeedChips()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("إبقاء طبقة الصوت", Modifier.weight(1f))
                    GlassSwitch(AppPrefs.keepPitch, { AppPrefs.updateKeepPitch(it) })
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("تم", color = TM.VioletSoft) } }
    )
}

/** شعار T-Music يُكتب بالفرشاة كما في شاشة الافتتاح، ويتحرك مع ميلان الهاتف. اضغط عليه لإعادة الحركة. */
@Composable
fun LogoHero(modifier: Modifier = Modifier) {
    val brush = ImageBitmap.imageResource(R.drawable.tm_brush)
    val text = ImageBitmap.imageResource(R.drawable.tm_text)
    val glyph = ImageBitmap.imageResource(R.drawable.tm_t)
    val white = remember { ColorFilter.tint(Color.White) }
    val black = remember { ColorFilter.tint(Color.Black) }
    val rnd = remember { java.util.Random(7) }
    val rb0 = remember { FloatArray(64) { rnd.nextFloat() } }
    val rb1 = remember { FloatArray(64) { rnd.nextFloat() } }
    val rs0 = remember { FloatArray(90) { rnd.nextFloat() } }
    val t = remember { Animatable(0f) }
    var replay by remember { mutableIntStateOf(0) }
    val tilt = rememberTilt()

    LaunchedEffect(replay) {
        t.snapTo(0f)
        t.animateTo(4.9f, tween(4900, easing = LinearEasing))
    }
    Canvas(
        modifier.fillMaxWidth().height(230.dp)
            .pointerInput(Unit) { detectTapGestures { replay++ } }
            .graphicsLayer {
                if (AppPrefs.logoTilt) {
                    cameraDistance = 14f * density
                    rotationY = tilt.x * 16f
                    rotationX = -tilt.y * 12f
                    translationX = tilt.x * 28f * density
                    translationY = tilt.y * 10f * density
                }
            }
    ) {
        tmLogoDraw(t.value, brush, text, glyph, white, black, rb0, rb1, rs0, fill = .9f, heightFill = 1f)
    }
}

// ---------- لبنات الواجهة ----------
private val GroupTints = listOf(Color(0xFF0A84FF), Color(0xFF30D158), Color(0xFFFF9F0A), Color(0xFFFF453A), Color(0xFFBF5AF2), Color(0xFF64D2FF), Color(0xFF8E8E93))

/** أيقونة داخل مربع مدوّر بتدرّج لوني ناعم (بدل الأيقونة الرمادية المجرّدة). */
@Composable
private fun IconBadge(icon: ImageVector, tint: Color, size: androidx.compose.ui.unit.Dp = 36.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.24f)).background(tint), Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.6f), tint = Color.White)
    }
}

/** مجموعة إعدادات: اضغط العنوان لتطويها أو تفتحها. */
@Composable
private fun Group(title: String, icon: ImageVector, index: Int, content: @Composable ColumnScope.() -> Unit) {
    val open = LocalSettingsOpen.current
    val setOpen = LocalSettingsSet.current
    when (open) {
        null -> Row(
            Modifier.fillMaxWidth().bounceClick(0.99f) { setOpen(title) }
                .drawBehind {
                    drawLine(TM.Separator, androidx.compose.ui.geometry.Offset(60.dp.toPx(), size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 0.5.dp.toPx())
                }
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon, GroupTints[index % GroupTints.size], 30.dp)
            Spacer(Modifier.width(14.dp))
            Text(title, Modifier.weight(1f), fontSize = 17.sp)
            Icon(Icons.Rounded.ChevronLeft, null, tint = TM.Muted)
        }
        title -> Column(
            Modifier.fadeUp(0).padding(horizontal = 16.dp).fillMaxWidth().glassCard(22.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) { content() }
        else -> {}
    }
}

val LocalSettingsOpen = androidx.compose.runtime.compositionLocalOf<String?> { null }
val LocalSettingsSet = androidx.compose.runtime.compositionLocalOf<(String?) -> Unit> { {} }

@Composable
private fun SeekStylePicker() {
    val names = listOf("iOS", "نجوم", "نيون", "شرطات", "موجة")
    Column(Modifier.padding(vertical = 10.dp)) {
        Text("شكل شريط التقدم", fontSize = 15.sp)
        Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            names.forEachIndexed { i, n ->
                val on = AppPrefs.seekStyle == i
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) TM.Violet else TM.Raised)
                        .clickable { AppPrefs.updateSeekStyle(i) }.padding(horizontal = 16.dp, vertical = 8.dp)
                ) { Text(n, color = if (on) Color.White else TM.Text, fontSize = 14.sp) }
            }
        }
    }
}

@Composable
private fun AppearancePicker() {
    val names = listOf("تلقائي", "فاتح", "داكن")
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(10.dp)).background(TM.Raised).padding(3.dp)) {
        names.forEachIndexed { i, n ->
            val on = TM.appearance == i
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) TM.Surface else Color.Transparent)
                    .clickable { TM.applyAppearance(i) }.padding(vertical = 8.dp),
                Alignment.Center
            ) { Text(n, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) TM.Violet else TM.Text) }
        }
    }
}

private fun Modifier.hairline(): Modifier = this.drawBehind {
    drawLine(TM.Separator, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 0.5.dp.toPx())
}

@Composable
private fun SwitchRow(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.hairline().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (sub != null) Text(sub, color = TM.Muted, fontSize = 11.sp)
        }
        GlassSwitch(checked, onChange)
    }
}

@Composable
private fun Label(text: String) = Text(text, color = TM.Muted, fontSize = 13.sp)

@Composable
private fun ActionRow(icon: ImageVector, title: String, sub: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().bounceClick(0.99f, onClick).hairline().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, GroupTints[(title.length + (sub?.length ?: 0)) % GroupTints.size], 34.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title)
            if (sub != null) Text(sub, color = TM.Muted, fontSize = 11.sp)
        }
        Icon(Icons.Rounded.ChevronLeft, null, tint = TM.Muted)
    }
}

/** القرآن دون إنترنت: تنزيل نص كل السور مرة واحدة. */
@Composable
private fun QuranOfflineGroup() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { QuranOffline.refresh(ctx) }
    Group("القرآن دون إنترنت", Icons.Rounded.MenuBook, 4) {
        val n = QuranOffline.ready
        Text(
            if (n >= QuranOffline.TOTAL) "النص كامل على جهازك ✔ (114 سورة)" else "المحفوظ على الجهاز: $n من ${QuranOffline.TOTAL} سورة",
            color = if (n >= QuranOffline.TOTAL) TM.Emerald else TM.Gold, fontWeight = FontWeight.SemiBold, fontSize = 13.sp
        )
        Text(
            "بعد التنزيل تُقرأ كل السور دون اتصال. التلاوة الصوتية ما زالت تحتاج إنترنت.",
            color = TM.Muted, fontSize = 12.sp
        )
        if (QuranOffline.failed) Text("تعذّر التنزيل، تأكد من الإنترنت ثم أعد المحاولة.", color = TM.Gold, fontSize = 12.sp)
        if (n < QuranOffline.TOTAL) {
            Button({ scope.launch { QuranOffline.downloadAll(ctx) } }, Modifier.fillMaxWidth(), enabled = !QuranOffline.busy) {
                Text(if (QuranOffline.busy) "جارٍ التنزيل… $n / ${QuranOffline.TOTAL}" else "تنزيل القرآن كاملًا")
            }
        }
    }
}

/** إعدادات Now Bar: حالة إذن الإشعارات + أزرار الصلاحيات. */
@Composable
private fun NowBarGroup(toast: (String) -> Unit) {
    val ctx = LocalContext.current
    var ok by remember { mutableStateOf(NowBar.notifOk(ctx)) }
    val launcher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { ok = NowBar.notifOk(ctx) }
    LaunchedEffect(Unit) { while (true) { ok = NowBar.notifOk(ctx); delay(2000) } }
    Group("Now Bar والنشاط الجاري", Icons.Rounded.NotificationsActive, 3) {
        Text(
            if (ok) "إذن الإشعارات: مفعّل ✔" else "إذن الإشعارات: غير مفعّل",
            color = if (ok) TM.Emerald else TM.Gold, fontWeight = FontWeight.SemiBold, fontSize = 13.sp
        )
        NowBar.promotedOk(ctx)?.let { pr ->
            Text(
                if (pr) "الإشعار المميّز (الشريحة): مفعّل ✔" else "الإشعار المميّز (الشريحة): غير مفعّل — فعّله من الزر أدناه",
                color = if (pr) TM.Emerald else TM.Gold, fontWeight = FontWeight.SemiBold, fontSize = 13.sp
            )
        }
        Text(
            "ليظهر التشغيل في Now Bar وشريحة شريط الحالة (سامسونج One UI 7/8) أو الإشعار المميّز (أندرويد 16): اسمح بالإشعارات ثم فعّل «الإشعارات الحيّة» لـ T Music من الصفحة التالية. إن لم يدعمها نظامك فلن تظهر، ويبقى إشعار التشغيل العادي.",
            color = TM.Muted, fontSize = 12.sp
        )
        if (!ok) {
            Button({
                if (android.os.Build.VERSION.SDK_INT >= 33) launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                else NowBar.openSettings(ctx)
            }, Modifier.fillMaxWidth()) { Text("السماح بالإشعارات") }
        }
        ActionRow(Icons.Rounded.Search, "فحص الكبسولة", "يعرض هل الإشعار منشور ومرقّى من النظام") {
            toast(LiveUpdateNotifier.diagnose(ctx))
        }
        ActionRow(Icons.Rounded.OpenInNew, "فتح إعدادات الإشعارات الحيّة", "فعّل Now Bar / الإشعار المميّز لـ T Music") {
            NowBar.openSettings(ctx)
            if (!ok) toast("اسمح بالإشعارات أولًا")
        }
    }
}

/** التبويب الخامس: كل الإعدادات في مكان واحد. */
@Composable
fun SettingsTab(ui: PlayerUi) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAccount by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    if (showAccount) AccountDialog { showAccount = false }
    if (showProfile) ProfileEditDialog { showProfile = false }

    val wp = remember { ctx.getSharedPreferences("tm_widget", Context.MODE_PRIVATE) }
    var wAlpha by remember { mutableFloatStateOf(wp.getInt("alpha", 255) / 255f) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(SleepTimer.endAt) {
        while (SleepTimer.endAt > 0L) { now = System.currentTimeMillis(); delay(1000) }
    }
    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()

    val openState = rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(openState.value != null) { openState.value = null }
    androidx.compose.animation.AnimatedContent(
        targetState = openState.value,
        transitionSpec = {
            val ease = androidx.compose.animation.core.CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
            val push = targetState != null
            val d = if (push) 1 else -1
            (androidx.compose.animation.slideInHorizontally(tween(420, easing = ease)) { it * d / 3 } + androidx.compose.animation.fadeIn(tween(300))) togetherWith
                (androidx.compose.animation.slideOutHorizontally(tween(420, easing = ease)) { -it * d / 3 } + androidx.compose.animation.fadeOut(tween(200)))
        },
        modifier = Modifier.fillMaxSize().clipToBounds(),
        label = "settings-nav"
    ) { cur ->
    androidx.compose.runtime.CompositionLocalProvider(LocalSettingsOpen provides cur, LocalSettingsSet provides { openState.value = it }) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp + LocalBarInset.current)) {
        if (cur != null) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().bounceClick(0.98f) { openState.value = null }.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ChevronLeft, null, tint = TM.Violet)
                Text("الإعدادات", color = TM.Violet, fontSize = 17.sp)
            }
            Text(cur, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).padding(bottom = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Right, style = MaterialTheme.typography.headlineMedium)
        } else {
        LogoHero(Modifier.padding(top = 4.dp))
        Text(
            "الإعدادات", Modifier.fadeUp(0).fillMaxWidth().padding(horizontal = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Right,
            style = MaterialTheme.typography.headlineMedium
        )
        Text("اضغط الشعار لإعادة الحركة، وحرّك هاتفك ليتحرك", Modifier.fadeUp(1).fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Right, color = TM.Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))

        // بلاطات سريعة: اسحبها بإصبعك فتتبعك وترجع بنابض
        Column(Modifier.fadeUp(2).fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp).glassCard(22.dp)) {
            QuickTile(Icons.Rounded.Equalizer, "الإيكولايزر", if (Eq.enabled) "مفعّل" else "متوقف", Modifier) { EqUi.show(ctx) }
            QuickTile(Icons.Rounded.Speed, "السرعة", AppPrefs.speedLabel(), Modifier) {
                val i = SPEEDS.indexOf(AppPrefs.speed)
                AppPrefs.updateSpeed(SPEEDS[(i + 1).mod(SPEEDS.size)])
            }
            QuickTile(Icons.Rounded.Bedtime, "مؤقّت النوم", if (SleepTimer.endAt > 0L) "يعمل" else "30 د", Modifier) {
                if (SleepTimer.endAt > 0L) { SleepTimer.cancel(); toast("أُلغي المؤقّت") } else { SleepTimer.start(30); toast("سيتوقف التشغيل بعد 30 دقيقة") }
            }
        }
        Spacer(Modifier.height(8.dp))

        }
        Column(
            if (cur == null) Modifier.fadeUp(3).padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().glassCard(22.dp)
            else Modifier
        ) {
        // الحساب
        Group("الحساب", Icons.Rounded.AccountCircle, 2) {
            Row(Modifier.fillMaxWidth().clickable { showProfile = true }, verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatar(44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(Profile.name.ifBlank { "اكتب اسمك" }, fontWeight = FontWeight.SemiBold)
                    Text(if (Cloud.signedIn) "متصل · نسخك الاحتياطي محفوظ" else "غير مسجّل الدخول", color = TM.Muted, fontSize = 11.sp)
                }
                Icon(Icons.Rounded.Edit, null, tint = TM.Muted)
            }
            ActionRow(Icons.Rounded.CloudSync, "الحساب والنسخ الاحتياطي", "تسجيل الدخول واستعادة بياناتك") { showAccount = true }
        }

        // التشغيل
        Group("التشغيل", Icons.Rounded.PlayCircle, 3) {
            SeekStylePicker()
            Label("سرعة التشغيل (تعمل أيضًا مع القرآن والمحاضرات)")
            SpeedChips()
            SwitchRow("إبقاء طبقة الصوت", "تغيير السرعة بدون تغيير نغمة الصوت", AppPrefs.keepPitch) { AppPrefs.updateKeepPitch(it) }
            SwitchRow("انتقال متلاشٍ بين الأغاني", "يخفت الصوت في نهاية الأغنية ويرتفع في بداية التالية", TM.fade) { TM.applyFade(it) }
            Label("مؤقّت النوم")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60, 90).forEach { m ->
                    AssistChip({ SleepTimer.start(m); toast("سيتوقف التشغيل بعد $m دقيقة") }, label = { Text("$m د") })
                }
            }
            if (SleepTimer.endAt > 0L) {
                val rem = ((SleepTimer.endAt - now) / 60_000L).coerceAtLeast(0L) + 1
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("سيتوقف التشغيل بعد نحو $rem دقيقة", Modifier.weight(1f), color = TM.VioletSoft, fontSize = 13.sp)
                    TextButton({ SleepTimer.cancel() }) { Text("إلغاء", color = TM.Muted) }
                }
            }
            ActionRow(Icons.Rounded.Equalizer, "الإيكولايزر", "ضبط الأصوات والباس") { EqUi.show(ctx) }
        }

        // السيارة والتلقائيات
        Group("السيارة والتلقائيات", Icons.Rounded.DirectionsCar, 3) {
            ActionRow(Icons.Rounded.DirectionsCar, "وضع السيارة", "شاشة سوداء بأزرار ضخمة") { CarMode.on = true }
            SwitchRow("جلب الكلمات تلقائيًا", "يبحث عن الكلمات المتزامنة عند فتح أغنية بلا كلمات", AppPrefs.autoLyrics) { AppPrefs.updateAutoLyrics(it) }
            Text("شفافية الزجاج: من صافٍ إلى معتم", color = TM.Muted)
            Box(
                Modifier.fillMaxWidth().padding(top = 6.dp).height(150.dp).clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF5AA9E6), Color(0xFFA9D2F2), Color(0xFF4C8B47), Color(0xFF1F3D24))))
            ) {
                Box(Modifier.align(Alignment.TopStart).padding(22.dp).size(34.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(0xFFFFE082)))
                Box(Modifier.align(Alignment.CenterEnd).padding(end = 30.dp).size(70.dp, 36.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(0.85f)))
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth().height(46.dp)
                        .glass(RoundedCornerShape(23.dp), strength = 1.3f).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = TM.Text)
                    Spacer(Modifier.width(10.dp))
                    Text("بحث", color = TM.Text.copy(0.85f))
                }
            }
            GlassSlider(Glass.tint, { Glass.tint = it }, { Glass.save() })
            Text("الصافي أكثر شفافية، والمعتم يزيد التباين مع المحتوى والعناصر.", color = TM.Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))
            SwitchRow("تخطي الصمت", "يتجاوز المقاطع الصامتة أثناء التشغيل", AppPrefs.skipSilence) { AppPrefs.updateSkipSilence(it) }
            SwitchRow("تشغيل عند توصيل السماعات", "سماعات سلكية أو بلوتوث أو USB؛ ويتوقف التشغيل عند فصلها", AppPrefs.autoPlayOnConnect) { AppPrefs.updateAutoPlayOnConnect(it) }
            Text("للعرض في Android Auto: وصّل الهاتف بالسيارة وفعّل المصادر غير المعروفة من إعدادات Android Auto إن لم يظهر التطبيق.", color = TM.Muted, fontSize = 11.sp)
        }

        // الزجاج السائل والأداء
        Group("الزجاج السائل والأداء", Icons.Rounded.AutoAwesome, 3) {
            val act = remember(ctx) { ctx.hostActivity() }
            val rates = remember(act) { act?.let { Glass.supportedRates(it) } ?: listOf(60) }
            val cur = remember(act, Glass.fps) { act?.let { Glass.currentRate(it) } ?: 60 }
            Text("المستوى الحالي: ${Glass.tierName} · شاشتك تعمل الآن بـ $cur هرتز", color = TM.Muted, fontSize = 12.sp)
            Label("جودة الزجاج")
            GlassSegmented(listOf("تلقائي", "أداء", "زجاج", "سائل"), Glass.quality.coerceIn(0, 3), { Glass.quality = it; Glass.save() })
            Label("معدل الإطارات (الشاشة تدعم: ${rates.joinToString(" / ")} هرتز)")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(Glass.fps == 0, { Glass.fps = 0; Glass.save(); act?.let { Glass.applyRefresh(it) } }, label = { Text("تلقائي") })
                listOf(30, 60, 90, 120).forEach { r ->
                    FilterChip(Glass.fps == r, {
                        Glass.fps = r; Glass.save(); act?.let { Glass.applyRefresh(it) }
                        if (r !in rates) toast("شاشتك لا تدعم $r هرتز بالضبط، اخترتُ أقرب معدل مدعوم")
                    }, label = { Text("$r") })
                }
                FilterChip(Glass.fps == -1, { Glass.fps = -1; Glass.save(); act?.let { Glass.applyRefresh(it) } }, label = { Text("الأقصى") })
            }
            SwitchRow("عدّاد الفريمات", "يعرض الفريمات الحقيقية فوق الشاشة لتتأكد أن المعدل مطبّق", Glass.showFps) { Glass.showFps = it; Glass.save() }
            SwitchRow("حركة الخلفية واللمعان", "أوقفها لتوفير البطارية وتخفيف الحمل", Glass.motion) { Glass.motion = it; Glass.save() }
            SwitchRow("خفض الجودة تلقائيًا عند التقطيع", "يراقب سلاسة الرسم ويخفّض المؤثرات وحده إن تعثّر الجهاز", Glass.adaptive) { Glass.adaptive = it; Glass.save() }
            if (Glass.penalty > 0) ActionRow(Icons.Rounded.Refresh, "إعادة ضبط الأداء التلقائي", "رجوع إلى أعلى مستوى يناسب جهازك") { Glass.resetAuto(); toast("أُعيد الضبط") }
        }

        // Now Bar / النشاط الجاري
        NowBarGroup { toast(it) }
        QuranOfflineGroup()

        // الصوت
        Group("الصوت", Icons.Rounded.VolumeUp, 3) {
            SwitchRow("شريط الصوت الخاص بالتطبيق", "أزرار الهاتف تُظهر شريط T Music في الأعلى بدل لوحة النظام", VolBoost.hudOn) { VolBoost.hudOn = it; VolBoost.saveSettings() }
            Label("أقصى تعزيز للصوت فوق 100%")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("معطّل" to 100, "150%" to 150, "200%" to 200, "300%" to 300).forEach { (n, v) ->
                    FilterChip(VolBoost.maxPercent == v, {
                        VolBoost.maxPercent = v; if (VolBoost.percent > v) VolBoost.set(v); VolBoost.saveSettings()
                    }, label = { Text(n) })
                }
            }
            Text("اضغط زر رفع الصوت وهو في أقصاه ليبدأ التعزيز. فوق 150% قد يتشوه الصوت ويرهق السمع.", color = TM.Muted, fontSize = 11.sp)
        }

        // الجودة
        Group("الجودة", Icons.Rounded.HighQuality, 4) {
            Label("جودة تنزيل MP3 (كيلوبت/ثانية) — الأعلى أفضل صوتًا وأكبر حجمًا")
            QualityChips()
            Label("جودة بثّ أغاني الإنترنت")
            GlassSegmented(listOf("عالية", "منخفضة · توفير باقة"), if (AppPrefs.streamHigh) 0 else 1, { AppPrefs.updateStreamHigh(it == 0) })
            Text("تُطبَّق جودة البث على نتائج البحث الجديدة.", color = TM.Muted, fontSize = 11.sp)
        }

        // المظهر
        Group("المظهر", Icons.Rounded.Palette, 5) {
            LensThemeToggle()
            AppearancePicker()
            GlassSegmented(listOf("افتراضي", "داكن", "AMOLED", "حسب الوقت"), TM.mode.coerceIn(0, 3), { TM.applyMode(it) })
            SwitchRow("غلاف دائري يدور كأسطوانة", null, TM.vinyl) { TM.applyVinyl(it) }
            SwitchRow("وضع الكريسماس ورأس السنة 2027 🎄", "ثلج يهطل، ثلج على الرفوف، قبعة على تيكو، وعدّاد رأس السنة", AppPrefs.xmas) { AppPrefs.updateXmas(it) }
            if (AppPrefs.xmas) androidx.compose.material3.TextButton(onClick = { Snow.plow() }) { androidx.compose.material3.Text("🚜 جرّافة الثلج: امسح الثلج المتراكم") }
            SwitchRow("حركة الشعار مع ميلان الهاتف", "يتحرك الشعار هنا عند إمالة الهاتف", AppPrefs.logoTilt) { AppPrefs.updateLogoTilt(it) }
            Label("هالة تيكو")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TikoLook.auraNames.forEachIndexed { i, n -> FilterChip(TikoLook.aura == i, { TikoLook.chooseAura(i) }, label = { Text(n) }) }
            }
            Label("قبعة تيكو")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TikoLook.hatNames.forEachIndexed { i, n -> FilterChip(TikoLook.hat == i, { TikoLook.chooseHat(i) }, label = { Text(n) }) }
            }
            SwitchRow("إظهار تيكو", "الشخصية المتحركة في التطبيق", TikoKit.enabled) { TikoKit.chooseEnabled(it) }
            SwitchRow("أصوات تيكو", "مؤثرات قصيرة عند التفاعل", TikoKit.soundOn) { TikoKit.chooseSound(it) }
            SwitchRow("نغمة الافتتاح", "الصوت القصير عند فتح التطبيق", AppPrefs.introSound) { AppPrefs.updateIntroSound(it) }
            SwitchRow("إبقاء الشاشة مضاءة", "أثناء فتح شاشة التشغيل (مفيد مع الكلمات)", AppPrefs.keepOn) { AppPrefs.updateKeepOn(it) }
            Label("التبويب الذي يفتح عليه التطبيق")
            val startIds = listOf(0, 2, 3, 4)
            GlassSegmented(listOf("الرئيسية", "مكتبتي", "التنزيلات", "الإعدادات"), startIds.indexOf(AppPrefs.startTab).coerceAtLeast(0), { AppPrefs.updateStartTab(startIds[it]) })
        }

        // الويدجت
        Group("الويدجت", Icons.Rounded.Widgets, 6) {
            Label("شفافية الويدجت")
            LiquidSlider(
                wAlpha, { wAlpha = it }, valueRange = 0.2f..1f,
                onValueChangeFinished = {
                    wp.edit().putInt("alpha", (wAlpha * 255).toInt()).apply()
                    PlayerWidget.push(ctx, null); QuranWidget.push(ctx)
                }
            )
        }

        // التحديثات
        Group("التحديثات", Icons.Rounded.SystemUpdate, 7) {
            Text("الإصدار الحالي: ${Updater.LABEL}  (${BuildConfig.VERSION_NAME})", fontWeight = FontWeight.SemiBold)
            if (Updater.status.isNotBlank()) Text(Updater.status, color = TM.Muted, fontSize = 12.sp)
            if (Updater.progress >= 0f || Updater.busy) UpdateProgressBar(Updater.progress)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ scope.launch { runCatching { Updater.check(ctx.applicationContext, true) } } }, enabled = !Updater.busy) { Text("تحقّق الآن") }
                if (Updater.available) Button({ scope.launch { runCatching { Updater.apply(ctx.applicationContext) } } }, enabled = !Updater.busy) { Text("حدّث الآن") }
            }
            SwitchRow("التحقق التلقائي من التحديثات", "عند فتح التطبيق، وتظهر لك لافتة «حدّث الآن» في الأسفل", AppPrefs.autoUpdate) { AppPrefs.updateAutoUpdate(it); Updater.schedule(ctx) }
        }

        // البيانات
        Group("البيانات والتخزين", Icons.Rounded.Storage, 8) {
            if (Cloud.ready(ctx) && Cloud.signedIn) ActionRow(Icons.Rounded.CloudUpload, "نسخ احتياطي الآن", "حفظ المفضلة والألبومات والإعدادات") {
                scope.launch { runCatching { Cloud.backup(ctx.applicationContext, true) }; toast("تم طلب النسخ الاحتياطي") }
            }
            ActionRow(Icons.Rounded.CleaningServices, "مسح الملفات المؤقتة", "ملفات التحديث القديمة وذاكرة الصور") {
                val n = runCatching { ctx.cacheDir.listFiles()?.filter { it.isFile }?.onEach { it.delete() }?.size ?: 0 }.getOrDefault(0)
                toast(if (n > 0) "تم مسح $n ملف" else "لا توجد ملفات مؤقتة")
            }
            ActionRow(Icons.Rounded.Refresh, "إعادة فحص المكتبة", "إن لم تظهر أغانٍ جديدة نسختها للجهاز") { Mp3Dl.refreshLibrary(); toast("جاري تحديث المكتبة") }
        }

        // حول
        Group("حول التطبيق", Icons.Rounded.Info, 9) {
            Text("T Music · ${Updater.LABEL}", fontWeight = FontWeight.SemiBold)
            Text("مشغّل موسيقى وقرآن وتنزيلات، يعمل بدون إعلانات.", color = TM.Muted, fontSize = 12.sp)
        }
        }
    }
    }
    }
}
