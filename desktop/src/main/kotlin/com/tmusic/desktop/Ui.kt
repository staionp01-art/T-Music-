package com.tmusic.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.swing.JFileChooser

// ألوان التطبيق نفسها (مأخوذة من Theme.kt في نسخة أندرويد)
private val Ink = Color(0xFF000000)
private val Surf = Color(0xFF1C1C1E)
private val Raised = Color(0xFF2C2C2E)
private val Signal = Color(0xFF0A84FF)
private val Muted = Color(0xFF98989F)

private enum class Tab(val label: String, val icon: ImageVector) {
    SONGS("الأغاني", Icons.Rounded.MusicNote),
    ALBUMS("الألبومات", Icons.Rounded.Album),
    ARTISTS("الفنانون", Icons.Rounded.Person),
    SETTINGS("الإعدادات", Icons.Rounded.Settings)
}

fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)
}

@Composable
fun App() {
    var folders by remember { mutableStateOf(Store.folders()) }
    var scanKey by remember { mutableIntStateOf(0) }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var scanning by remember { mutableStateOf(true) }
    var tab by remember { mutableStateOf(Tab.SONGS) }
    var detail by remember { mutableStateOf<Pair<String, List<Track>>?>(null) }

    LaunchedEffect(folders, scanKey) {
        scanning = true
        tracks = Library.scan(folders)
        scanning = false
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Signal, onPrimary = Color.White, background = Ink, onBackground = Color.White,
                surface = Surf, onSurface = Color.White, surfaceVariant = Raised, onSurfaceVariant = Muted
            )
        ) {
            Surface(Modifier.fillMaxSize(), color = Ink) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val compact = maxWidth < 720.dp
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            if (!compact) Sidebar(tab) { tab = it; detail = null }
                            Column(Modifier.weight(1f).fillMaxHeight()) {
                                if (compact) CompactTabs(tab) { tab = it; detail = null }
                                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                                    val d = detail
                                    when {
                                        d != null -> DetailView(d.first, d.second) { detail = null }
                                        tab == Tab.SETTINGS -> SettingsView(
                                            folders, tracks.size, scanning,
                                            onFolders = { folders = it; Store.saveFolders(it) },
                                            onRescan = { scanKey++ }
                                        )
                                        scanning && tracks.isEmpty() -> Center { CircularProgressIndicator() }
                                        tracks.isEmpty() -> EmptyView { tab = Tab.SETTINGS }
                                        tab == Tab.SONGS -> SongsView(tracks)
                                        tab == Tab.ALBUMS -> AlbumsView(tracks) { n, l -> detail = n to l }
                                        tab == Tab.ARTISTS -> ArtistsView(tracks) { n, l -> detail = n to l }
                                    }
                                }
                            }
                        }
                        PlayerBar(compact)
                    }
                }
            }
        }
    }
}

@Composable private fun Center(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }

@Composable private fun Sidebar(tab: Tab, onTab: (Tab) -> Unit) {
    Column(Modifier.width(220.dp).fillMaxHeight().background(Surf).padding(12.dp)) {
        Text("T Music", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Signal, modifier = Modifier.padding(12.dp, 16.dp, 12.dp, 20.dp))
        Tab.values().forEach { t ->
            val sel = t == tab
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (sel) Raised else Color.Transparent).clickable { onTab(t) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(t.icon, null, tint = if (sel) Signal else Muted)
                Spacer(Modifier.width(12.dp))
                Text(t.label, color = if (sel) Color.White else Muted, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable private fun CompactTabs(tab: Tab, onTab: (Tab) -> Unit) {
    TabRow(selectedTabIndex = tab.ordinal, containerColor = Surf, contentColor = Signal) {
        Tab.values().forEach { t ->
            androidx.compose.material3.Tab(selected = t == tab, onClick = { onTab(t) }, icon = { Icon(t.icon, t.label) })
        }
    }
}

@Composable private fun EmptyView(onSettings: () -> Unit) = Center {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.MusicNote, null, tint = Muted, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text("لا توجد أغانٍ بعد", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text("أضف مجلد موسيقى من الإعدادات (MP3 ‏/ M4A ‏/ WAV)", color = Muted, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(16.dp))
        Button(onClick = onSettings) { Text("فتح الإعدادات") }
    }
}

// ---------------- الأغاني ----------------
@Composable private fun SongsView(all: List<Track>) {
    var q by remember { mutableStateOf("") }
    val list = remember(all, q) {
        if (q.isBlank()) all else all.filter {
            it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true)
        }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            q, { q = it }, singleLine = true, placeholder = { Text("ابحث في ${all.size} أغنية") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), shape = RoundedCornerShape(14.dp)
        )
        TrackList(list)
    }
}

@Composable private fun TrackList(list: List<Track>, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxSize()) {
        itemsIndexed(list, key = { _, t -> t.path }) { i, t ->
            val cur = Player.current?.path == t.path
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (cur) Raised else Color.Transparent)
                    .clickable { Player.play(list, i) }.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Art(t.path, Modifier.size(44.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (cur) Signal else Color.White, fontWeight = FontWeight.Medium)
                    Text(t.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted, fontSize = 13.sp)
                }
                if (t.durationMs > 0) Text(fmt(t.durationMs), color = Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable private fun Art(path: String?, modifier: Modifier, radius: Dp = 8.dp) {
    val img by produceState<ImageBitmap?>(null, path) {
        value = if (path == null) null else withContext(Dispatchers.IO) { Library.artwork(path) }
    }
    Box(modifier.clip(RoundedCornerShape(radius)).background(Raised), contentAlignment = Alignment.Center) {
        val b = img
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.MusicNote, null, tint = Muted)
    }
}

// ---------------- الألبومات والفنانون ----------------
@Composable private fun AlbumsView(all: List<Track>, onOpen: (String, List<Track>) -> Unit) {
    val albums = remember(all) { all.groupBy { it.album }.entries.sortedBy { it.key.lowercase() } }
    LazyVerticalGrid(GridCells.Adaptive(160.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(albums, key = { it.key }) { (name, songs) ->
            Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { onOpen(name, songs) }) {
                Art(songs.first().path, Modifier.fillMaxWidth().aspectRatio(1f), 12.dp)
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
                Text(songs.first().artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable private fun ArtistsView(all: List<Track>, onOpen: (String, List<Track>) -> Unit) {
    val artists = remember(all) { all.groupBy { it.artist }.entries.sortedByDescending { it.value.size } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 12.dp)) {
        items(artists.size, key = { artists[it].key }) { i ->
            val (name, songs) = artists[i]
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onOpen(name, songs) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Art(songs.first().path, Modifier.size(48.dp), 24.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                    Text("${songs.size} أغنية", color = Muted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable private fun DetailView(title: String, list: List<Track>, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "رجوع") }
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Button({ Player.play(list, 0) }) { Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(4.dp)); Text("تشغيل") }
        }
        TrackList(list)
    }
}

// ---------------- الإعدادات ----------------
private fun chooseFolder(): String? {
    val ch = JFileChooser().apply { fileSelectionMode = JFileChooser.DIRECTORIES_ONLY; dialogTitle = "اختر مجلد الموسيقى" }
    return if (ch.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) ch.selectedFile.absolutePath else null
}

@Composable private fun SettingsView(
    folders: List<String>, count: Int, scanning: Boolean,
    onFolders: (List<String>) -> Unit, onRescan: () -> Unit
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 16.dp)) {
        item { Text("مجلدات الموسيقى", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        items(folders.size, key = { folders[it] }) { i ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(10.dp)).background(Surf).padding(start = 14.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Folder, null, tint = Muted)
                Spacer(Modifier.width(10.dp))
                Text(folders[i], Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = LocalTextStyle.current.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr))
                IconButton({ onFolders(folders - folders[i]) }) { Icon(Icons.Rounded.Delete, "حذف", tint = Muted) }
            }
        }
        item {
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button({ chooseFolder()?.let { if (it !in folders) onFolders(folders + it) } }) {
                    Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text("إضافة مجلد")
                }
                OutlinedButton(onRescan, enabled = !scanning) {
                    Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.width(6.dp)); Text(if (scanning) "جارٍ الفحص…" else "إعادة الفحص")
                }
            }
            Text("$count أغنية في المكتبة", color = Muted, modifier = Modifier.padding(top = 12.dp))
            Text("الصيغ المدعومة حاليًا: MP3 ‏/ M4A ‏/ AAC ‏/ WAV ‏/ AIFF", color = Muted, fontSize = 13.sp)
            Text("T Music لسطح المكتب — النسخة 1.158", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 24.dp))
        }
    }
}

// ---------------- شريط التشغيل ----------------
@Composable private fun PlayerBar(compact: Boolean) {
    val t = Player.current
    Surface(color = Surf, tonalElevation = 4.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            SeekBar()
            // أزرار التحكم والمنزلق تبقى بترتيب LTR كما في كل مشغّلات الموسيقى
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Art(t?.path, Modifier.size(if (compact) 40.dp else 52.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(t?.title ?: "اختر أغنية", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(t?.artist ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted, fontSize = 13.sp)
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!compact) IconButton(Player::toggleShuffle) {
                            Icon(Icons.Rounded.Shuffle, "عشوائي", tint = if (Player.shuffle) Signal else Muted)
                        }
                        IconButton(Player::previous) { Icon(Icons.Rounded.SkipPrevious, "السابق", Modifier.size(28.dp)) }
                        FilledIconButton(Player::toggle, Modifier.size(48.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color.Black)) {
                            Icon(if (Player.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "تشغيل/إيقاف", Modifier.size(30.dp))
                        }
                        IconButton({ Player.next() }) { Icon(Icons.Rounded.SkipNext, "التالي", Modifier.size(28.dp)) }
                        if (!compact) IconButton(Player::cycleRepeat) {
                            Icon(if (Player.repeat == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "تكرار", tint = if (Player.repeat != 0) Signal else Muted)
                        }
                    }
                }
                if (!compact) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (Player.volume == 0f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, null, tint = Muted)
                            Slider(Player.volume, Player::changeVolume, Modifier.width(120.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun SeekBar() {
    var drag by remember { mutableStateOf<Float?>(null) }
    val max = maxOf(1L, Player.durationMs).toFloat()
    val value = (drag ?: Player.positionMs.toFloat()).coerceIn(0f, max)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(fmt(value.toLong()), color = Muted, fontSize = 12.sp, modifier = Modifier.width(44.dp))
            Slider(
                value, { drag = it }, Modifier.weight(1f),
                valueRange = 0f..max,
                onValueChangeFinished = { drag?.let { Player.seek(it.toLong()) }; drag = null }
            )
            Text(fmt(Player.durationMs), color = Muted, fontSize = 12.sp, modifier = Modifier.width(44.dp))
        }
    }
}
