package com.uzumakimods.glassplayer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player

data class Detail(val title: String, val songs: List<Song>)
data class AlbumItem(val name: String, val artist: String, val songs: List<Song>)

@Composable
fun App(vm: PlayerViewModel) {
    val ctx = LocalContext.current
    val audioPerm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, audioPerm) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        granted = res[audioPerm] == true
        if (granted) vm.scan()
    }
    val request = {
        launcher.launch(
            if (Build.VERSION.SDK_INT >= 33) arrayOf(audioPerm, Manifest.permission.POST_NOTIFICATIONS)
            else arrayOf(audioPerm)
        )
    }
    LaunchedEffect(Unit) { if (granted) vm.scan() else request() }

    val accent = Accents[vm.accentIndex].color
    MaterialTheme(colorScheme = darkColorScheme(primary = accent)) {
        CompositionLocalProvider(LocalGlass provides vm.glass) {
            Box(Modifier.fillMaxSize()) {
                Backdrop(vm.current, accent, vm.artBackdrop)
                if (granted) Shell(vm, accent) else PermissionScreen(accent) { request() }
            }
        }
    }
}

@Composable
fun PermissionScreen(accent: Color, onRequest: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().glass(RoundedCornerShape(32.dp)).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.MusicNote, null, tint = accent, modifier = Modifier.size(52.dp))
            Spacer(Modifier.height(12.dp))
            Text("Glass Player", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Allow access to your music so the library can be scanned. Everything stays offline on your phone.",
                color = Color.White.copy(0.7f), textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onRequest, colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                Text("Allow access", color = Color.White)
            }
        }
    }
}

@Composable
fun Shell(vm: PlayerViewModel, accent: Color) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var showNow by remember { mutableStateOf(false) }

    BackHandler(enabled = showNow) { showNow = false }
    BackHandler(enabled = !showNow && detail != null) { detail = null }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            val d = detail
            when {
                d != null -> DetailScreen(d, vm, accent) { detail = null }
                tab == 0 -> SongsScreen(vm, accent)
                tab == 1 -> AlbumsScreen(vm, accent) { detail = it }
                tab == 2 -> ArtistsScreen(vm, accent) { detail = it }
                else -> SettingsScreen(vm, accent)
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            val cur = vm.current
            if (cur != null) {
                MiniPlayer(vm, cur, accent) { showNow = true }
                Spacer(Modifier.height(8.dp))
            }
            NavBar(tab, accent) { tab = it; detail = null }
        }

        AnimatedVisibility(
            visible = showNow && vm.current != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            NowPlaying(vm, accent) { showNow = false }
        }
    }
}

// ---------- shared pieces ----------

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(10.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = Color.White.copy(0.6f), fontSize = 14.sp)
        }
        trailing()
    }
}

@Composable
fun GlassIconButton(icon: ImageVector, desc: String, tint: Color = Color.White, onClick: () -> Unit) {
    Box(
        Modifier.padding(start = 8.dp).size(44.dp).glass(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, desc, tint = tint) }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).glass(RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, null, tint = Color.White.copy(0.7f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("Search songs, artists, albums", color = Color.White.copy(0.45f))
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun EmptyState(text: String) {
    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White.copy(0.6f), textAlign = TextAlign.Center)
    }
}

@Composable
fun SongRow(song: Song, playing: Boolean, accent: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtImage(song, Modifier.size(52.dp), accent, 14.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title, color = if (playing) accent else Color.White,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                "${song.artist} • ${fmt(song.durationMs)}", color = Color.White.copy(0.6f),
                fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ---------- tabs ----------

@Composable
fun SongsScreen(vm: PlayerViewModel, accent: Color) {
    var q by rememberSaveable { mutableStateOf("") }
    val list = remember(vm.songs, q) {
        if (q.isBlank()) vm.songs
        else vm.songs.filter { it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true) }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Library", "${vm.songs.size} songs") {
            GlassIconButton(Icons.Rounded.Shuffle, "Shuffle") { if (list.isNotEmpty()) vm.play(list.shuffled(), 0) }
            GlassIconButton(Icons.Rounded.Refresh, "Rescan") { vm.scan() }
        }
        SearchField(q) { q = it }
        if (vm.scanning) {
            LinearProgressIndicator(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                color = accent, trackColor = Color.White.copy(0.1f)
            )
        }
        if (list.isEmpty() && !vm.scanning) EmptyState("No music found.\nAdd songs to your phone and tap rescan.")
        LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 200.dp)) {
            itemsIndexed(list, key = { _, s -> s.id }) { i, s ->
                SongRow(s, vm.current?.id == s.id, accent) { vm.play(list, i) }
            }
        }
    }
}

@Composable
fun AlbumsScreen(vm: PlayerViewModel, accent: Color, onOpen: (Detail) -> Unit) {
    val albums = remember(vm.songs) {
        vm.songs.groupBy { it.album }
            .map { (n, l) -> AlbumItem(n, l.first().artist, l) }
            .sortedBy { it.name.lowercase() }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Albums", "${albums.size} albums")
        if (albums.isEmpty()) EmptyState("No albums yet.")
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 200.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(albums, key = { it.name }) { a ->
                Column(
                    Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp))
                        .clickable { onOpen(Detail(a.name, a.songs)) }.padding(10.dp)
                ) {
                    ArtImage(a.songs.first(), Modifier.fillMaxWidth().aspectRatio(1f), accent, 16.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(a.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${a.artist} • ${a.songs.size}", color = Color.White.copy(0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun ArtistsScreen(vm: PlayerViewModel, accent: Color, onOpen: (Detail) -> Unit) {
    val artists = remember(vm.songs) {
        vm.songs.groupBy { it.artist }.toList().sortedBy { it.first.lowercase() }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Artists", "${artists.size} artists")
        if (artists.isEmpty()) EmptyState("No artists yet.")
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 200.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(artists, key = { it.first }) { (name, list) ->
                Row(
                    Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp))
                        .clickable { onOpen(Detail(name, list)) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtImage(list.first(), Modifier.size(48.dp), accent, 24.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${list.size} songs", color = Color.White.copy(0.6f), fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun DetailScreen(d: Detail, vm: PlayerViewModel, accent: Color, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            d.title, "${d.songs.size} songs",
            leading = { GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack) }
        ) {
            GlassIconButton(Icons.Rounded.Shuffle, "Shuffle") { vm.play(d.songs.shuffled(), 0) }
            GlassIconButton(Icons.Rounded.PlayArrow, "Play", tint = accent) { vm.play(d.songs, 0) }
        }
        LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 200.dp)) {
            itemsIndexed(d.songs, key = { _, s -> s.id }) { i, s ->
                SongRow(s, vm.current?.id == s.id, accent) { vm.play(d.songs, i) }
            }
        }
    }
}

@Composable
fun SettingCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .glass(RoundedCornerShape(24.dp)).padding(16.dp)
    ) {
        Text(title, color = Color.White.copy(0.7f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
fun SettingsScreen(vm: PlayerViewModel, accent: Color) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 200.dp)) {
        ScreenHeader("Settings", "Make it yours")

        SettingCard("Accent colour") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Accents.forEachIndexed { i, a ->
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).background(a.color)
                            .then(if (i == vm.accentIndex) Modifier.border(3.dp, Color.White, CircleShape) else Modifier)
                            .clickable { vm.setAccent(i) }
                    )
                }
            }
        }

        SettingCard("Glass strength") {
            Slider(
                value = vm.glass,
                onValueChange = { vm.updateGlass(it) },
                valueRange = 0.05f..0.30f,
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(0.2f))
            )
        }

        SettingCard("Backdrop") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Album art blur", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Off = animated aurora only", color = Color.White.copy(0.6f), fontSize = 13.sp)
                }
                Switch(
                    checked = vm.artBackdrop,
                    onCheckedChange = { vm.setArt(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color.White)
                )
            }
        }

        SettingCard("Library scan") {
            Text("Ignore tracks shorter than", color = Color.White, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 30, 60).forEach { s ->
                    val sel = vm.minSeconds == s
                    Text(
                        if (s == 0) "None" else "${s}s",
                        color = Color.White,
                        modifier = Modifier.clip(CircleShape)
                            .background(if (sel) accent.copy(0.45f) else Color.White.copy(0.1f))
                            .clickable { vm.setMinSeconds(s) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(onClick = { vm.scan() }, colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                Text(if (vm.scanning) "Scanning…" else "Rescan library", color = Color.White)
            }
        }

        Text(
            "Glass Player 1.0 • fully offline",
            color = Color.White.copy(0.4f), fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp), textAlign = TextAlign.Center
        )
    }
}

// ---------- player UI ----------

@Composable
fun NavBar(tab: Int, accent: Color, onTab: (Int) -> Unit) {
    val items = listOf(
        "Songs" to Icons.Rounded.MusicNote,
        "Albums" to Icons.Rounded.Album,
        "Artists" to Icons.Rounded.Person,
        "Settings" to Icons.Rounded.Settings
    )
    Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(30.dp)).padding(6.dp)) {
        items.forEachIndexed { i, (label, icon) ->
            val sel = tab == i
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                    .background(if (sel) accent.copy(0.30f) else Color.Transparent)
                    .clickable { onTab(i) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, label, tint = if (sel) Color.White else Color.White.copy(0.6f))
                Text(label, fontSize = 11.sp, color = if (sel) Color.White else Color.White.copy(0.6f))
            }
        }
    }
}

@Composable
fun MiniPlayer(vm: PlayerViewModel, song: Song, accent: Color, onOpen: () -> Unit) {
    Box(Modifier.fillMaxWidth().glass(RoundedCornerShape(26.dp), 0.04f).clickable(onClick = onOpen)) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ArtImage(song, Modifier.size(48.dp), accent, 16.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = Color.White.copy(0.65f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { vm.togglePlay() }) {
                Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            IconButton(onClick = { vm.next() }) {
                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White)
            }
        }
        val frac = if (vm.duration > 0) (vm.position.toFloat() / vm.duration).coerceIn(0f, 1f) else 0f
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(frac).height(3.dp).background(accent))
    }
}

@Composable
fun NowPlaying(vm: PlayerViewModel, accent: Color, onClose: () -> Unit) {
    val song = vm.current ?: return
    Box(
        Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
    ) {
        Backdrop(song, accent, vm.artBackdrop)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).glass(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Close", tint = Color.White)
                }
                Text(
                    "NOW PLAYING", color = Color.White.copy(0.7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.size(44.dp))
            }
            Spacer(Modifier.height(22.dp))
            Box(Modifier.fillMaxWidth().aspectRatio(1f).glass(RoundedCornerShape(40.dp), 0.04f).padding(10.dp)) {
                ArtImage(song, Modifier.fillMaxSize(), accent, 30.dp)
            }
            Spacer(Modifier.height(22.dp))
            Text(song.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text(song.artist, color = Color.White.copy(0.7f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))

            var drag by remember { mutableStateOf<Float?>(null) }
            val dur = vm.duration.coerceAtLeast(1L)
            Slider(
                value = drag ?: (vm.position.toFloat() / dur).coerceIn(0f, 1f),
                onValueChange = { drag = it },
                onValueChangeFinished = { drag?.let { vm.seek((it * dur).toLong()) }; drag = null },
                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(0.2f))
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                Text(fmt(vm.position), color = Color.White.copy(0.6f), fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(fmt(vm.duration), color = Color.White.copy(0.6f), fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.toggleShuffle() }) {
                    Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (vm.shuffle) accent else Color.White.copy(0.7f))
                }
                IconButton(onClick = { vm.prev() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(36.dp))
                }
                Box(
                    Modifier.size(76.dp).glass(CircleShape, 0.08f).background(accent.copy(0.35f)).clickable { vm.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Color.White, modifier = Modifier.size(42.dp))
                }
                IconButton(onClick = { vm.next() }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = { vm.cycleRepeat() }) {
                    Icon(
                        if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        "Repeat",
                        tint = if (vm.repeatMode != Player.REPEAT_MODE_OFF) accent else Color.White.copy(0.7f)
                    )
                }
            }
            Spacer(Modifier.weight(1f))

            Row(
                Modifier.glass(RoundedCornerShape(22.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Bedtime, null, tint = Color.White.copy(0.8f), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (vm.sleepLeftMin > 0) "Stops in ${vm.sleepLeftMin} min" else "Sleep timer",
                    color = Color.White.copy(0.85f), fontSize = 13.sp
                )
                listOf(0, 15, 30, 60).forEach { m ->
                    val sel = (m == 0 && vm.sleepLeftMin == 0)
                    Text(
                        if (m == 0) "Off" else "${m}m", color = Color.White, fontSize = 13.sp,
                        modifier = Modifier.padding(start = 6.dp).clip(CircleShape)
                            .background(if (sel) accent.copy(0.45f) else Color.White.copy(0.1f))
                            .clickable { vm.setSleep(m) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
