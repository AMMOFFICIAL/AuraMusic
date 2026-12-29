package com.auramusic.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Ink = Color(0xFF0B0C10)
private val Panel = Color(0xFF171923)
private val Purple = Color(0xFF9B8CFF)
private val Muted = Color(0xFF9699A8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        PlayerController.initialize(this)
        setContent { AuraApp() }
    }
}

@Composable
fun AuraApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val tracks = remember { mutableStateListOf<MusicTrack>() }
    val current by PlayerController.current.collectAsState()
    val playing by PlayerController.playing.collectAsState()
    val position by PlayerController.position.collectAsState()
    val duration by PlayerController.duration.collectAsState()
    val queue by PlayerController.queue.collectAsState()
    var tab by remember { mutableStateOf("Home") }
    var search by remember { mutableStateOf("") }
    var dark by remember { mutableStateOf(true) }
    var showPlayer by remember { mutableStateOf(false) }
    var sleepMinutes by remember { mutableIntStateOf(0) }
    var sleepActive by remember { mutableStateOf(false) }
    var playlists by remember { mutableStateOf(listOf<PlaylistEntity>()) }
    var totalPlays by remember { mutableIntStateOf(0) }
    var uniquePlayed by remember { mutableIntStateOf(0) }
    var lyricsText by remember { mutableStateOf("") }
    var topTracks by remember { mutableStateOf(listOf<TopTrackRow>()) }
    var favoriteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showCreate by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var addTracksTo by remember { mutableStateOf<PlaylistEntity?>(null) }
    var selectedTrackIds by remember { mutableStateOf(setOf<Long>()) }
    var newPlaylist by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val dao = remember { AuraDatabase.get(context).playlistDao() }
    val lyricsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: "" }.onSuccess { lyricsText = it }
    }
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            tracks.clear()
            tracks.addAll(MusicRepository(context).scan())
        }
    }
    fun scan() {
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            tracks.clear()
            tracks.addAll(MusicRepository(context).scan())
        } else scanner.launch(permission)
    }
    LaunchedEffect(Unit) {
        AuraPreferences.darkMode(context).collect { dark = it }
    }
    LaunchedEffect(Unit) { AuraPreferences.favorites(context).collect { favoriteIds = it } }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(Unit) {
        playlists = dao.getPlaylists()
        totalPlays = dao.totalPlays()
        uniquePlayed = dao.uniqueTracksPlayed()
        topTracks = dao.mostPlayed()
        scan()
        while (true) { delay(500); PlayerController.tick() }
    }
    LaunchedEffect(sleepActive, sleepMinutes) {
        if (sleepActive && sleepMinutes > 0) {
            delay(sleepMinutes * 60_000L)
            PlayerController.pause()
            sleepActive = false
        }
    }
    LaunchedEffect(current?.id) {
        current?.let { item ->
            dao.recordPlay(PlayHistoryEntity(trackId = item.id, title = item.title, artist = item.artist))
            totalPlays = dao.totalPlays()
            uniquePlayed = dao.uniqueTracksPlayed()
            topTracks = dao.mostPlayed()
        }
    }
    val filtered = tracks.filter {
        it.title.contains(search, true) || it.artist.contains(search, true) || it.album.contains(search, true)
    }
    MaterialTheme(colorScheme = if (dark) darkColorScheme(
        background = Ink, surface = Panel, primary = Purple, onBackground = Color.White,
        onSurface = Color.White, secondary = Color(0xFF69D6C7)
    ) else lightColorScheme(primary = Color(0xFF6554D9))) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize()) {
                    TopBar(onScan = ::scan)
                    when (tab) {
                        "Home" -> HomeScreen(
                            tracks = tracks, current = current, playing = playing,
                            favorites = favoriteIds, mostPlayed = topTracks,
                            onPlay = { i -> PlayerController.play(context, tracks, i); showPlayer = true },
                            onPlayList = { list -> if (list.isNotEmpty()) { PlayerController.play(context, list); showPlayer = true } },
                            onAll = { tab = "Library" },
                            onFavorite = { item, value -> scope.launch { AuraPreferences.setFavorite(context, item.id, value) } }
                        )
                        "Library" -> LibraryScreen(filtered, search, { search = it }, onPlay = { i -> PlayerController.play(context, filtered, i); showPlayer = true }, onScan = ::scan)
                        "Search" -> SearchScreen(filtered, search, { search = it }, onPlay = { i -> PlayerController.play(context, filtered, i); showPlayer = true })
                        "Playlists" -> PlaylistScreen(playlists, onCreate = { showCreate = true },
                            onDelete = { item -> scope.launch { dao.deletePlaylist(item); playlists = dao.getPlaylists() } },
                            onAddTracks = { addTracksTo = it; selectedTrackIds = emptySet() },
                            onPlay = { item -> scope.launch { val ids = dao.getTrackIds(item.id); val chosen = ids.mapNotNull { id -> tracks.firstOrNull { it.id == id } }; if (chosen.isNotEmpty()) { PlayerController.play(context, chosen); showPlayer = true } } })
                        else -> SettingsScreen(dark, { value -> dark = value; scope.launch { AuraPreferences.setDarkMode(context, value) } }, sleepMinutes, { sleepMinutes = it; sleepActive = it > 0 }, sleepActive, onEqualizer = { PlayerController.attachEqualizer(); showEqualizer = true }, totalPlays = totalPlays, uniquePlayed = uniquePlayed, topTracks = topTracks)
                    }
                    Spacer(Modifier.height(if (current != null) 142.dp else 78.dp))
                }
                if (current != null) {
                    MiniPlayer(current!!, playing, position, duration,
                        onClick = { showPlayer = true }, onToggle = { PlayerController.toggle() }, onNext = { PlayerController.next() },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
                }
                NavigationBar(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    containerColor = Panel
                ) {
                    listOf("Home", "Library", "Search", "Playlists", "Settings").forEach { item ->
                        val icon = when (item) {
                            "Home" -> Icons.Default.Home
                            "Library" -> Icons.Default.LibraryMusic
                            "Search" -> Icons.Default.Search
                            "Playlists" -> Icons.Default.QueueMusic
                            else -> Icons.Default.Settings
                        }
                        NavigationBarItem(selected = tab == item, onClick = { tab = item },
                            icon = { Icon(icon, null) }, label = { Text(item, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Purple, indicatorColor = Purple.copy(alpha = .15f)))
                    }
                }
                if (showPlayer && current != null) {
                    PlayerScreen(current!!, playing, position, duration, queue,
                        onClose = { showPlayer = false }, onToggle = { PlayerController.toggle() },
                        onNext = { PlayerController.next() }, onPrevious = { PlayerController.previous() },
                        onSeek = { PlayerController.seekTo(it) }, onQueue = { tab = "Library"; showPlayer = false },
                        lyricsText = lyricsText, onImportLyrics = { lyricsPicker.launch(arrayOf("text/*", "application/octet-stream")) },
                        onQueueTrack = { index -> PlayerController.playQueueItem(context, index) },
                        modifier = Modifier.fillMaxSize())
                }

                if (showEqualizer) {
                    AlertDialog(onDismissRequest = { showEqualizer = false },
                        title = { Text("Audio equalizer") },
                        text = {
                            val count = PlayerController.equalizerBandCount()
                            if (count == 0) Text("The device does not expose an equalizer for the current playback session.")
                            else Column(Modifier.heightIn(max = 390.dp).verticalScroll(rememberScrollState())) {
                                val range = PlayerController.equalizerRange()
                                repeat(count) { band ->
                                    var level by remember(band) { mutableFloatStateOf(PlayerController.equalizerBandLevel(band).toFloat()) }
                                    Text("${PlayerController.equalizerBandFrequency(band)} Hz", fontSize = 11.sp, color = Muted)
                                    Slider(value = level, onValueChange = { level = it; PlayerController.setEqualizerBandLevel(band, it.toInt().toShort()) }, valueRange = range[0].toFloat()..range[1].toFloat())
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { showEqualizer = false }) { Text("Done") } })
                }
                if (addTracksTo != null) {
                    AlertDialog(onDismissRequest = { addTracksTo = null },
                        title = { Text("Add songs to ${addTracksTo!!.name}") },
                        text = {
                            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                                items(tracks) { item ->
                                    Row(Modifier.fillMaxWidth().clickable { selectedTrackIds = if (item.id in selectedTrackIds) selectedTrackIds - item.id else selectedTrackIds + item.id }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = item.id in selectedTrackIds, onCheckedChange = { checked -> selectedTrackIds = if (checked) selectedTrackIds + item.id else selectedTrackIds - item.id })
                                        Column { Text(item.title, maxLines = 1); Text(item.artist, color = Muted, fontSize = 10.sp) }
                                    }
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { val target = addTracksTo!!; scope.launch { selectedTrackIds.forEach { dao.addTrack(PlaylistTrackEntity(target.id, it)) }; addTracksTo = null } }) { Text("Add ${selectedTrackIds.size}") } },
                        dismissButton = { TextButton(onClick = { addTracksTo = null }) { Text("Cancel") } })
                }
                if (showCreate) {
                    AlertDialog(onDismissRequest = { showCreate = false },
                        title = { Text("New playlist") },
                        text = { OutlinedTextField(newPlaylist, { newPlaylist = it }, label = { Text("Playlist name") }) },
                        confirmButton = { TextButton(onClick = { if (newPlaylist.isNotBlank()) scope.launch { dao.insertPlaylist(PlaylistEntity(name = newPlaylist.trim())); playlists = dao.getPlaylists() }; newPlaylist = ""; showCreate = false }) { Text("Create") } },
                        dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } })
                }
            }
        }
    }
}

@Composable
fun TopBar(onScan: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Purple), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.GraphicEq, null, tint = Ink, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text("AURA", fontSize = 12.sp, color = Purple, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Text("MUSIC", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
        }
        IconButton(onClick = onScan) { Icon(Icons.Default.Refresh, "Rescan library", tint = Muted) }
    }
}

@Composable
fun HomeScreen(
    tracks: List<MusicTrack>,
    current: MusicTrack?,
    playing: Boolean,
    favorites: Set<String>,
    mostPlayed: List<TopTrackRow>,
    onPlay: (Int) -> Unit,
    onPlayList: (List<MusicTrack>) -> Unit,
    onAll: () -> Unit,
    onFavorite: (MusicTrack, Boolean) -> Unit
) {
    var sortMode by remember { mutableStateOf("Recently added") }
    var showAll by remember { mutableStateOf(false) }
    val sorted = remember(tracks, sortMode) {
        when (sortMode) {
            "Title A–Z" -> tracks.sortedBy { it.title.lowercase() }
            "Artist A–Z" -> tracks.sortedBy { it.artist.lowercase() }
            "Album" -> tracks.sortedWith(compareBy<MusicTrack> { it.album.lowercase() }.thenBy { it.title.lowercase() })
            "Longest" -> tracks.sortedByDescending { it.duration }
            else -> tracks.sortedByDescending { it.dateAdded }
        }
    }
    val favoriteTracks = tracks.filter { it.id.toString() in favorites }
    val artists = tracks.map { it.artist }.distinct().sorted()
    val albums = tracks.distinctBy { it.albumId }.sortedBy { it.album.lowercase() }

    LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("YOUR MUSIC, YOUR WORLD", color = Purple, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text("Good music.\nGood moment.", fontSize = 29.sp, lineHeight = 33.sp, fontWeight = FontWeight.ExtraBold)
                    Text("A personal soundtrack, ready when you are.", color = Muted, fontSize = 12.sp)
                }
                Box(Modifier.size(48.dp).clip(CircleShape).background(Purple.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.GraphicEq, null, tint = Purple, modifier = Modifier.size(27.dp))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onClick = { onPlayList(tracks) }, enabled = tracks.isNotEmpty(), modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.PlayArrow, null); Text("Play all")
                }
                OutlinedButton(onClick = { onPlayList(tracks.shuffled()) }, enabled = tracks.isNotEmpty(), modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.Shuffle, null); Text("Shuffle")
                }
            }
        }
        if (current != null) {
            item {
                Text("CONTINUE LISTENING", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Panel).clickable { onPlayList(listOf(current)) }.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    AlbumArtwork(current, Modifier.size(54.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(current.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(if (playing) "Now playing • ${current.artist}" else current.artist, color = Muted, fontSize = 11.sp)
                    }
                    Icon(if (playing) Icons.Default.VolumeUp else Icons.Default.PlayArrow, null, tint = Purple)
                }
            }
        }
        item {
            SectionTitle("Recently added", "VIEW ALL", onAll)
            if (tracks.isEmpty()) EmptyLibrary()
            else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                sorted.take(6).forEach { item ->
                    Column(Modifier.width(112.dp).clickable { onPlay(tracks.indexOf(item)) }) {
                        AlbumArtwork(item, Modifier.fillMaxWidth().aspectRatio(1f))
                        Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        Text(item.artist, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (favoriteTracks.isNotEmpty()) {
            item {
                SectionTitle("Your favorites", "VIEW ALL", onAll)
                favoriteTracks.take(5).forEach { item ->
                    TrackRow(item, onClick = { onPlay(tracks.indexOf(item)) }, favorite = true, onFavorite = { onFavorite(item, false) })
                }
            }
        }
        if (mostPlayed.isNotEmpty()) {
            item {
                Text("MOST PLAYED", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                mostPlayed.take(5).forEachIndexed { index, item ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", color = Purple, fontWeight = FontWeight.Bold, modifier = Modifier.width(25.dp))
                        Column(Modifier.weight(1f)) { Text(item.title, maxLines = 1, fontSize = 13.sp); Text(item.artist, color = Muted, fontSize = 10.sp) }
                        Text("${item.playCount} plays", color = Muted, fontSize = 10.sp)
                    }
                }
            }
        }
        item {
            SectionTitle("Explore albums", "ALL SONGS", onAll)
            if (albums.isEmpty()) Text("Albums appear after scanning music.", color = Muted, fontSize = 12.sp)
            else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                albums.take(6).forEach { album ->
                    val albumTracks = tracks.filter { it.albumId == album.albumId }
                    Column(Modifier.width(112.dp).clickable { onPlayList(albumTracks) }) {
                        AlbumArtwork(album, Modifier.fillMaxWidth().aspectRatio(1f))
                        Text(album.album, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        Text("${albumTracks.size} tracks", color = Muted, fontSize = 10.sp)
                    }
                }
            }
        }
        item {
            Text("ARTISTS", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
            artists.take(12).chunked(3).forEach { rowArtists ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowArtists.forEach { artist -> AssistChip(onClick = { onPlayList(tracks.filter { it.artist == artist }) }, label = { Text(artist, maxLines = 1) }) }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("All your songs", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("${tracks.size} tracks on this device", color = Muted, fontSize = 11.sp)
                }
                TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "COLLAPSE" else "SHOW ALL", color = Purple) }
            }
            var menu by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { menu = true }) { Icon(Icons.Default.Sort, null, modifier = Modifier.size(17.dp)); Text(sortMode, fontSize = 11.sp) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf("Recently added", "Title A–Z", "Artist A–Z", "Album", "Longest").forEach { mode ->
                        DropdownMenuItem(text = { Text(mode) }, onClick = { sortMode = mode; menu = false })
                    }
                }
            }
            val visibleTracks = if (showAll) sorted else sorted.take(12)
            if (visibleTracks.isEmpty()) EmptyLibrary()
            else visibleTracks.forEach { item ->
                TrackRow(item, onClick = { onPlay(tracks.indexOf(item)) }, favorite = item.id.toString() in favorites, onFavorite = { onFavorite(item, it) })
            }
            if (!showAll && sorted.size > 12) TextButton(onClick = { showAll = true }, modifier = Modifier.fillMaxWidth()) { Text("Show all ${sorted.size} songs", color = Purple) }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
fun AlbumArtwork(track: MusicTrack, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, track.albumId) {
        value = runCatching { context.contentResolver.openInputStream(track.artworkUri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
    }
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Purple.copy(alpha = .65f), Color(0xFF25243A)))), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap!!.asImageBitmap(), contentDescription = "Album artwork for ${track.album}", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Default.Album, null, tint = Color.White.copy(alpha = .85f), modifier = Modifier.size(34.dp))
    }
}

@Composable
fun LibraryScreen(tracks: List<MusicTrack>, search: String, onSearch: (String) -> Unit, onPlay: (Int) -> Unit, onScan: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text("Your Library", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("${tracks.size} songs • Stored on this device", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp, bottom = 14.dp))
        OutlinedTextField(search, onSearch, Modifier.fillMaxWidth(), placeholder = { Text("Filter songs") },
            leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("SONGS", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
            TextButton(onClick = onScan) { Icon(Icons.Default.Refresh, null); Text(" Scan") }
        }
        if (tracks.isEmpty()) EmptyLibrary()
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(tracks) { track -> TrackRow(track, onClick = { onPlay(tracks.indexOf(track)) }) }
        }
    }
}

@Composable
fun SearchScreen(tracks: List<MusicTrack>, search: String, onSearch: (String) -> Unit, onPlay: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text("Find your vibe", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Search songs, artists and albums", color = Muted, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
        OutlinedTextField(search, onSearch, Modifier.fillMaxWidth(), placeholder = { Text("What do you want to hear?") },
            leadingIcon = { Icon(Icons.Default.Search, null) }, trailingIcon = { if (search.isNotEmpty()) IconButton(onClick = { onSearch("") }) { Icon(Icons.Default.Close, null) } },
            singleLine = true, shape = RoundedCornerShape(16.dp))
        Spacer(Modifier.height(15.dp))
        if (search.isNotBlank()) {
            Text("${tracks.size} RESULTS", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
            LazyColumn { items(tracks) { TrackRow(it, onClick = { onPlay(tracks.indexOf(it)) }) } }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(46.dp))
                    Text("Search your music library", color = Muted)
                }
            }
        }
    }
}

@Composable
fun PlaylistScreen(playlists: List<PlaylistEntity>, onCreate: () -> Unit, onDelete: (PlaylistEntity) -> Unit, onAddTracks: (PlaylistEntity) -> Unit, onPlay: (PlaylistEntity) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Playlists", fontSize = 28.sp, fontWeight = FontWeight.Bold); Text("Collections for every mood", color = Muted, fontSize = 12.sp) }
            FilledTonalIconButton(onClick = onCreate) { Icon(Icons.Default.Add, "Create playlist") }
        }
        Spacer(Modifier.height(20.dp))
        playlists.forEachIndexed { index, playlist ->
            val name = playlist.name
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp).clip(RoundedCornerShape(17.dp)).background(Panel).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(13.dp)).background(listOf(Purple, Color(0xFF4D9E95), Color(0xFFDAA56B))[index % 3].copy(alpha = .2f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.QueueMusic, null, tint = listOf(Purple, Color(0xFF4D9E95), Color(0xFFDAA56B))[index % 3])
                }
                Text(name, Modifier.weight(1f).padding(start = 13.dp), fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { onPlay(playlist) }) { Icon(Icons.Default.PlayArrow, "Play playlist", tint = Purple) }
                IconButton(onClick = { onAddTracks(playlist) }) { Icon(Icons.Default.Add, "Add songs", tint = Muted) }
                IconButton(onClick = { onDelete(playlist) }) { Icon(Icons.Default.DeleteOutline, "Delete playlist", tint = Muted) }
            }
        }
        Text("Playlists are stored locally in the Room database.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
fun SettingsScreen(dark: Boolean, onDark: (Boolean) -> Unit, sleepMinutes: Int, onSleep: (Int) -> Unit, sleepActive: Boolean, onEqualizer: () -> Unit, totalPlays: Int, uniquePlayed: Int, topTracks: List<TopTrackRow>) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text("Settings", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Make AuraMusic yours.", color = Muted, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp))
        SettingRow(Icons.Default.DarkMode, "Dark appearance", "Switch between dark and light theme") { Switch(dark, onDark) }
        SettingRow(Icons.Default.Equalizer, "Audio equalizer", "Open device audio effects") {
            TextButton(onClick = onEqualizer) { Text("ENABLE") }
        }
        Text("SLEEP TIMER", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
        Text("Pause playback after", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 12.dp)) {
            listOf(0, 15, 30, 45, 60).forEach { min ->
                FilterChip(selected = sleepMinutes == min, onClick = { onSleep(min) }, label = { Text(if (min == 0) "Off" else "${min}m") })
            }
        }
        Text(if (sleepActive) "Timer active • ${sleepMinutes} minutes" else "Choose a duration to activate the timer.", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(22.dp))
        SettingRow(Icons.Default.Notifications, "Playback notifications", "Media notification and lock-screen controls are provided by Android", null)
        SettingRow(Icons.Default.FolderOpen, "Music source", "Audio files indexed by Android MediaStore", null)
        Text("LISTENING STATISTICS", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("PLAYBACKS", totalPlays.toString(), Modifier.weight(1f))
            StatCard("UNIQUE TRACKS", uniquePlayed.toString(), Modifier.weight(1f))
        }
        if (topTracks.isNotEmpty()) {
            Text("MOST PLAYED", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
            topTracks.forEachIndexed { index, item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${index + 1}", color = Purple, fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                    Column(Modifier.weight(1f)) { Text(item.title, fontSize = 13.sp, maxLines = 1); Text(item.artist, color = Muted, fontSize = 10.sp) }
                    Text("${item.playCount} plays", color = Muted, fontSize = 10.sp)
                }
            }
        }
        SettingRow(Icons.Default.Info, "About AuraMusic", "Version 1.2.0 • Local-first music player", null)
    }
}

@Composable
fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, trailing: (@Composable () -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Purple, modifier = Modifier.size(23.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
        trailing?.invoke()
    }
}

@Composable
fun PlayerScreen(track: MusicTrack, playing: Boolean, position: Long, duration: Long, queue: List<MusicTrack>, onClose: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit, onSeek: (Long) -> Unit, onQueue: () -> Unit, lyricsText: String, onImportLyrics: () -> Unit, onQueueTrack: (Int) -> Unit, modifier: Modifier = Modifier) {
    var section by remember { mutableStateOf("Playing") }
    var shuffleOn by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(0) }
    val visualizerLevels by AudioVisualizer.levels.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val visualizerPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) AudioVisualizer.start(PlayerController.audioSessionId())
    }
    LaunchedEffect(track.id) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            AudioVisualizer.start(PlayerController.audioSessionId())
        } else {
            visualizerPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    DisposableEffect(Unit) { onDispose { AudioVisualizer.stop() } }
    Column(modifier.background(Brush.verticalGradient(listOf(Color(0xFF28243F), Ink))).padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.KeyboardArrowDown, "Close player") }
            Spacer(Modifier.weight(1f))
            Text("NOW PLAYING", fontSize = 10.sp, letterSpacing = 2.sp, color = Muted)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onQueue) { Icon(Icons.Default.QueueMusic, "Queue") }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().aspectRatio(1f).padding(14.dp).clip(RoundedCornerShape(30.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFB1A3FF), Color(0xFF4C3D91), Color(0xFF151525)))), contentAlignment = Alignment.Center) {
            AlbumArtwork(track, Modifier.fillMaxSize())
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.GraphicEq, null, tint = Color.White.copy(alpha = .9f), modifier = Modifier.size(92.dp))
                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth(.78f).height(58.dp)) {
                    val barWidth = size.width / (visualizerLevels.size * 1.7f)
                    visualizerLevels.forEachIndexed { index, level ->
                        val h = size.height * level.coerceIn(.06f, 1f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = .88f),
                            topLeft = androidx.compose.ui.geometry.Offset(index * barWidth * 1.7f, (size.height - h) / 2f),
                            size = androidx.compose.ui.geometry.Size(barWidth, h),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        Text(track.title, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track.artist, color = Muted, modifier = Modifier.padding(top = 5.dp))
        Spacer(Modifier.height(20.dp))
        Slider(value = if (duration > 0) position.coerceIn(0, duration).toFloat() else 0f, onValueChange = { onSeek(it.toLong()) }, valueRange = 0f..(duration.coerceAtLeast(1)).toFloat(), colors = SliderDefaults.colors(thumbColor = Purple, activeTrackColor = Purple))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(timeLabel(position), color = Muted, fontSize = 11.sp)
            Text(timeLabel(duration), color = Muted, fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { shuffleOn = PlayerController.toggleShuffle() }) { Icon(Icons.Default.Shuffle, "Shuffle", tint = if (shuffleOn) Purple else Muted) }
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, "Previous", modifier = Modifier.size(34.dp)) }
            FilledIconButton(onClick = onToggle, modifier = Modifier.size(66.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Purple, contentColor = Ink)) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play pause", modifier = Modifier.size(35.dp))
            }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, "Next", modifier = Modifier.size(34.dp)) }
            IconButton(onClick = { repeatMode = PlayerController.cycleRepeat() }) { Icon(Icons.Default.Repeat, "Repeat", tint = if (repeatMode == 0) Muted else Purple) }
        }
        Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
            listOf("Playing", "Lyrics", "Queue").forEach {
                TextButton(onClick = { section = it }) { Text(it, color = if (section == it) Purple else Muted) }
            }
        }
        when (section) {
            "Lyrics" -> Column(Modifier.fillMaxWidth().heightIn(max = 170.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = onImportLyrics) { Icon(Icons.Default.Subtitles, null); Text(" Import .LRC lyrics") }
                if (lyricsText.isBlank()) Text("No lyrics loaded. Import a local .lrc or text file.", color = Muted, fontSize = 12.sp)
                else LazyColumn { items(parseLyrics(lyricsText)) { line -> Text(line.second, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = if (position >= line.first) Color.White else Muted, fontWeight = if (position >= line.first) FontWeight.Bold else FontWeight.Normal) } }
            }
            "Queue" -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 170.dp)) {
                items(queue) { queued ->
                    val queueIndex = queue.indexOf(queued)
                    Row(Modifier.fillMaxWidth().clickable { onQueueTrack(queueIndex) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MusicNote, null, tint = Purple, modifier = Modifier.size(18.dp))
                        Column(Modifier.weight(1f).padding(start = 9.dp)) { Text(queued.title, maxLines = 1, fontSize = 12.sp); Text(queued.artist, color = Muted, fontSize = 10.sp) }
                        if (queued.id == track.id) Icon(Icons.Default.VolumeUp, null, tint = Purple)
                    }
                }
            }
            else -> Text("AURA • PURE SOUND", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 20.dp))
        }
        Spacer(Modifier.weight(.5f))
    }
}

@Composable
fun MiniPlayer(track: MusicTrack, playing: Boolean, position: Long, duration: Long, onClick: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF222331)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)).background(Purple.copy(alpha = .25f)), contentAlignment = Alignment.Center) { Icon(Icons.Default.MusicNote, null, tint = Purple) }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(track.artist, maxLines = 1, color = Muted, fontSize = 11.sp)
            }
            IconButton(onClick = onToggle) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play pause") }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, "Next") }
        }
        LinearProgressIndicator(progress = { if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(2.dp), color = Purple, trackColor = Color.Transparent)
    }
}

@Composable
fun TrackRow(track: MusicTrack, onClick: () -> Unit, favorite: Boolean = false, onFavorite: ((Boolean) -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onClick() }.padding(vertical = 7.dp, horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        AlbumArtwork(track, Modifier.size(48.dp))
        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("${track.artist} • ${track.album}", maxLines = 1, overflow = TextOverflow.Ellipsis, color = Muted, fontSize = 11.sp)
        }
        Text(track.durationLabel, color = Muted, fontSize = 10.sp)
        if (onFavorite != null) IconButton(onClick = { onFavorite(!favorite) }, modifier = Modifier.size(36.dp)) {
            Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Toggle favorite", tint = if (favorite) Purple else Muted)
        }
    }
}

@Composable
fun SectionTitle(title: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        TextButton(onClick = onAction) { Text(action, color = Purple, fontSize = 10.sp, letterSpacing = 1.sp) }
    }
}

@Composable
fun EmptyLibrary() {
    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.LibraryMusic, null, tint = Purple, modifier = Modifier.size(52.dp))
        Spacer(Modifier.height(12.dp))
        Text("Your music starts here", fontWeight = FontWeight.Bold)
        Text("Allow audio access to scan songs stored on your device.", color = Muted, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Panel).padding(15.dp)) {
        Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
        Text(value, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Purple)
    }
}

fun parseLyrics(raw: String): List<Pair<Long, String>> {
    val regex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")
    return raw.lineSequence().flatMap { line ->
        regex.findAll(line).map { match ->
            val minutes = match.groupValues[1].toLongOrNull() ?: 0L
            val seconds = match.groupValues[2].toLongOrNull() ?: 0L
            val fraction = match.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
            (minutes * 60_000 + seconds * 1_000 + fraction) to match.groupValues[4].trim()
        }
    }.sortedBy { it.first }.toList()
}

fun timeLabel(ms: Long): String {
    val sec = ms.coerceAtLeast(0) / 1000
    return "%d:%02d".format(sec / 60, sec % 60)
}
