package com.biblewordings.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.abs
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.FullscreenListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Settings
import com.biblewordings.app.video.Video
import com.biblewordings.app.video.VideoCategory
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val GROUP_DATE = 0
private const val GROUP_CHANNEL = 1
private const val GROUP_CATEGORY = 2

private const val F_ALL = "all"
private const val F_SAVED = "saved"
private const val F_NEW = "new"

private fun Video.localDate(): LocalDate? = publishedAt?.atZoneSameInstant(ZoneId.systemDefault())?.toLocalDate()

fun relativeTime(v: Video, lang: Lang): String {
    val ta = lang == Lang.TA
    val at = v.publishedAt ?: return ""
    val mins = ChronoUnit.MINUTES.between(at, OffsetDateTime.now()).coerceAtLeast(0)
    return when {
        mins < 60 -> if (ta) "$mins நிமி முன்" else "${mins}m ago"
        mins < 24 * 60 -> if (ta) "${mins / 60} மணி முன்" else "${mins / 60}h ago"
        mins < 7 * 24 * 60 -> if (ta) "${mins / (24 * 60)} நாள் முன்" else "${mins / (24 * 60)}d ago"
        else -> v.localDate()?.format(DateTimeFormatter.ofPattern("d MMM yyyy", if (ta) Locale("ta", "IN") else Locale.ENGLISH)) ?: ""
    }
}

private fun dateGroup(d: LocalDate?, lang: Lang): String {
    val ta = lang == Lang.TA
    if (d == null) return if (ta) "தேதி இல்லை" else "Undated"
    val today = LocalDate.now()
    val days = ChronoUnit.DAYS.between(d, today)
    return when {
        days <= 0 -> if (ta) "இன்று" else "Today"
        days == 1L -> if (ta) "நேற்று" else "Yesterday"
        days < 7 -> if (ta) "இந்த வாரம்" else "This week"
        d.year == today.year && d.month == today.month -> if (ta) "இந்த மாதம்" else "Earlier this month"
        else -> d.format(DateTimeFormatter.ofPattern("MMMM yyyy", if (ta) Locale("ta", "IN") else Locale.ENGLISH))
    }
}

/** The Videos page: latest videos from followed channels, grouped by date, channel or category. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideosScreen(state: AppState, s: Settings, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val channels by state.videos.channels.collectAsState()
    val videos by state.videos.videos.collectAsState()
    val saved by state.videos.saved.collectAsState()
    val watched by state.videos.watched.collectAsState()
    var manage by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(F_ALL) }
    var channelFilter by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableIntStateOf(GROUP_DATE) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(channels.size) {
        if (channels.isNotEmpty() && System.currentTimeMillis() - state.videos.lastRefresh > 30 * 60_000L) {
            state.refreshVideos { errors = it }
        }
    }
    if (manage) {
        ChannelsManager(state, s, onBack = { manage = false })
        return
    }
    if (channels.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("▶", fontSize = 48.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(tr("Watch your church's videos here", "உங்கள் சபையின் வீடியோக்களை இங்கே பாருங்கள்"),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(tr("Add your church's YouTube channel, or any sermon channel you follow. New sermons, live services and songs appear here, sorted for you.",
                    "உங்கள் சபையின் YouTube சேனலை அல்லது நீங்கள் பின்தொடரும் பிரசங்க சேனலைச் சேர்க்கவும். புதிய பிரசங்கங்கள், நேரலை ஆராதனைகள், பாடல்கள் வரிசைப்படுத்தப்பட்டு இங்கே வரும்."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { manage = true }) { Text(tr("Add a channel", "சேனல் சேர்")) }
        }
        return
    }

    val q = query.trim()
    val list = videos.filter { v ->
        (channelFilter.isEmpty() || v.channelKey == channelFilter) &&
            when (filter) {
                F_ALL -> true
                F_SAVED -> v.id in saved
                F_NEW -> v.id !in watched
                else -> v.category.name == filter
            } &&
            (q.isEmpty() || v.title.contains(q, true) || v.channelTitle.contains(q, true) || v.description.contains(q, true))
    }
    val groups: List<Pair<String, List<Video>>> = when (group) {
        GROUP_CHANNEL -> list.groupBy { it.channelTitle }.toList().sortedBy { it.first.lowercase() }
        GROUP_CATEGORY -> list.groupBy { it.category }.toList().sortedBy { it.first.ordinal }
            .map { (c, l) -> (c.icon + " " + c.label(s.lang)) to l }
        else -> list.groupBy { dateGroup(it.localDate(), s.lang) }.toList() // already newest first
    }
    val presentCats = videos.map { it.category }.distinct().sortedBy { it.ordinal }

    PullToRefreshBox(isRefreshing = state.videosRefreshing, onRefresh = { state.refreshVideos { errors = it } }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(query, { query = it }, Modifier.weight(1f), singleLine = true,
                        placeholder = { Text(tr("Search videos", "வீடியோக்களில் தேடு")) },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, null) } })
                    IconButton(onClick = { manage = true }) { Icon(Icons.Filled.Subscriptions, tr("Channels", "சேனல்கள்")) }
                }
            }
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    val opts = listOf(tr("By date", "தேதிப்படி"), tr("By channel", "சேனல்படி"), tr("By topic", "வகைப்படி"))
                    opts.forEachIndexed { i, l ->
                        SegmentedButton(group == i, { group = i }, SegmentedButtonDefaults.itemShape(i, opts.size)) { Text(l, maxLines = 1) }
                    }
                }
            }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(filter == F_ALL, { filter = F_ALL }, { Text(tr("All (${videos.size})", "அனைத்தும் (${videos.size})")) }) }
                    item { FilterChip(filter == F_NEW, { filter = F_NEW }, { Text(tr("Not watched", "பார்க்காதவை")) }) }
                    item { FilterChip(filter == F_SAVED, { filter = F_SAVED }, { Text(tr("Saved (${saved.size})", "சேமித்தவை (${saved.size})")) }) }
                    items(presentCats) { c -> FilterChip(filter == c.name, { filter = if (filter == c.name) F_ALL else c.name }, { Text(c.icon + " " + c.label(s.lang)) }) }
                }
            }
            if (channels.size > 1) item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(channels, key = { it.key }) { ch ->
                        FilterChip(channelFilter == ch.key, { channelFilter = if (channelFilter == ch.key) "" else ch.key },
                            { Text(ch.title, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                    }
                }
            }
            if (errors.isNotEmpty()) item {
                Text("⚠ " + tr("Couldn't load: ", "ஏற்ற முடியவில்லை: ") + errors.joinToString(", ") +
                        tr(" — check your internet and pull down to retry.", " — இணையத்தைச் சரிபார்த்து கீழே இழுத்து மீண்டும் முயலவும்."),
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            }
            if (list.isEmpty()) item {
                Text(
                    if (videos.isEmpty()) tr("No videos yet. Pull down to refresh.", "இன்னும் வீடியோக்கள் இல்லை. புதுப்பிக்கக் கீழே இழுக்கவும்.")
                    else tr("No videos match.", "பொருந்தும் வீடியோக்கள் இல்லை."),
                    Modifier.fillMaxWidth().padding(32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            groups.forEach { (title, items) ->
                item(key = "h_$title") {
                    Text(title + "  ·  ${items.size}", Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                items(items, key = { "${title}_${it.id}" }) { v ->
                    VideoRow(v, s.lang, v.id in saved, v.id in watched, onClick = { onOpen(v.id) },
                        onSave = { state.videos.toggleSaved(v.id) })
                }
            }
        }
    }
}

@Composable
fun VideoRow(v: Video, lang: Lang, saved: Boolean, watched: Boolean, onClick: () -> Unit, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top) {
        Box(Modifier.width(150.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Color.Black)) {
            AsyncImage(v.thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (watched) Surface(color = Color.Black.copy(alpha = 0.65f), shape = RoundedCornerShape(topStart = 8.dp),
                modifier = Modifier.align(Alignment.BottomEnd)) {
                Text(if (lang == Lang.TA) "✓ பார்த்தது" else "✓ Watched", color = Color.White, fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(v.title, maxLines = 3, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(2.dp))
            Text(v.channelTitle + " · " + relativeTime(v, lang), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(v.category.icon + " " + v.category.label(lang), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary)
        }
        IconButton(onClick = onSave, modifier = Modifier.size(36.dp)) {
            Icon(if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, tr("Save", "சேமி"),
                tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Add and remove followed channels/playlists; switch new-video notifications. */
@Composable
private fun ChannelsManager(state: AppState, s: Settings, onBack: () -> Unit) {
    val channels by state.videos.channels.collectAsState()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    BackHandler(onBack = onBack)
    val notFound = tr("Couldn't find that channel. Check the link and your internet connection.",
        "அந்தச் சேனல் கிடைக்கவில்லை. இணைப்பையும் இணையத்தையும் சரிபார்க்கவும்.")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PaneHeader(tr("YouTube channels", "YouTube சேனல்கள்"), onBack) }
        item {
            Text(tr("In the YouTube app, open the channel (or a playlist or any of its videos), tap Share → Copy link, and paste it here. You can also type the channel's @name.",
                    "YouTube செயலியில் சேனலை (அல்லது பிளேலிஸ்ட் / அதன் ஏதேனும் வீடியோவை) திறந்து, Share → Copy link தொட்டு, இங்கே ஒட்டவும். சேனலின் @பெயரையும் தட்டச்சு செய்யலாம்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            OutlinedTextField(input, { input = it; message = "" }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("https://youtube.com/@yourchurch") },
                trailingIcon = {
                    IconButton(onClick = { clipboard.getText()?.text?.let { input = it.trim() } }) {
                        Icon(Icons.Filled.ContentPaste, tr("Paste", "ஒட்டு"))
                    }
                })
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(enabled = input.isNotBlank() && !busy, onClick = {
                    busy = true; message = ""
                    scope.launch {
                        val r = state.addChannel(input)
                        busy = false
                        r.onSuccess { input = ""; message = "✓ " + it.title }
                        r.onFailure { message = notFound }
                    }
                }) { Text(tr("Add channel", "சேனல் சேர்")) }
                if (busy) CircularProgressIndicator(Modifier.padding(start = 12.dp).size(24.dp))
            }
        }
        if (message.isNotEmpty()) item {
            Text(message, color = if (message.startsWith("✓")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Notify me about new videos", "புதிய வீடியோக்கள் வந்தால் அறிவி"), Modifier.weight(1f))
                Switch(s.videoAlerts, { state.setVideoAlerts(it) })
            }
            HorizontalDivider()
        }
        items(channels, key = { it.key }) { ch ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (ch.isPlaylist) "≡" else "▶", color = MaterialTheme.colorScheme.primary, fontSize = 20.sp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(ch.title, fontWeight = FontWeight.SemiBold)
                    Text(if (ch.isPlaylist) tr("Playlist", "பிளேலிஸ்ட்") else tr("Channel", "சேனல்"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { state.removeChannel(ch.key) }) { Icon(Icons.Filled.Delete, tr("Remove", "நீக்கு")) }
            }
        }
        item {
            Text(tr("Each channel shows its latest 15 videos; older ones stay in the app once loaded.",
                    "ஒவ்வொரு சேனலிலும் சமீபத்திய 15 வீடியோக்கள் வரும்; ஏற்கெனவே ஏற்றியவை செயலியிலேயே இருக்கும்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

/**
 * YouTube's official IFrame player via android-youtube-player 13 (it sends the app as the origin,
 * which YouTube now requires). Pauses with the app's lifecycle; reports errors so we can offer YouTube.
 */
@Composable
private fun YouTubePlayer(
    id: String, modifier: Modifier,
    onFullscreen: (View?, (() -> Unit)?) -> Unit,
    onError: () -> Unit,
) {
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    AndroidView(
        factory = { ctx ->
            YouTubePlayerView(ctx).apply {
                enableAutomaticInitialization = false
                lifecycleOwner.lifecycle.addObserver(this)
                addFullscreenListener(object : FullscreenListener {
                    override fun onEnterFullscreen(fullscreenView: View, exitFullscreen: () -> Unit) = onFullscreen(fullscreenView, exitFullscreen)
                    override fun onExitFullscreen() = onFullscreen(null, null)
                })
                val options = IFramePlayerOptions.Builder(ctx).controls(1).fullscreen(1).rel(0).ivLoadPolicy(3).build()
                initialize(object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) { youTubePlayer.loadVideo(id, 0f) }
                    override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) { onError() }
                }, options)
            }
        },
        onRelease = { view ->
            lifecycleOwner.lifecycle.removeObserver(view)
            view.release()
        },
        modifier = modifier,
    )
}

private fun openInYouTube(ctx: Context, v: Video) {
    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(v.watchUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    catch (_: ActivityNotFoundException) { }
}

/** Plays a video inside the app with its details, actions and more from the same channel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(state: AppState, s: Settings, id: String, onBack: () -> Unit, onOpen: (String) -> Unit, onTakeNotes: (Video) -> Unit) {
    val ctx = LocalContext.current
    val v = state.videos.byId(id) ?: run { onBack(); return }
    val saved by state.videos.saved.collectAsState()
    val all by state.videos.videos.collectAsState()
    var fsView by remember { mutableStateOf<View?>(null) }
    var fsExit by remember { mutableStateOf<(() -> Unit)?>(null) }
    var failed by remember(id) { mutableStateOf(false) }
    var expanded by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) { state.videos.markWatched(id) }

    fun exitFullscreen() { val f = fsExit; fsView = null; fsExit = null; f?.invoke() }

    // Slide-down-to-close, like YouTube: the screen follows the finger and closes past a third of the height.
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(4000f) }
    var heightPx by remember { mutableFloatStateOf(0f) }
    var playerBottom by remember { mutableFloatStateOf(0f) }
    var closing by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    fun close() {
        if (closing) return
        closing = true
        scope.launch { drag.animateTo(heightPx.coerceAtLeast(1f), tween(220)); onBack() }
    }
    LaunchedEffect(heightPx > 0f) {
        if (heightPx > 0f) { drag.snapTo(heightPx); drag.animateTo(0f, tween(280, easing = FastOutSlowInEasing)) }
    }
    BackHandler(enabled = fsView == null) { close() }
    BackHandler(enabled = fsView != null) { exitFullscreen() }

    Box(Modifier.fillMaxSize().onSizeChanged { heightPx = it.height.toFloat() }) {
        val progress = if (heightPx > 0f) (drag.value / heightPx).coerceIn(0f, 1f) else 1f
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f * (1f - progress))))
        Box(
            Modifier.fillMaxSize()
                .pointerInput(fsView == null) {
                    if (fsView != null) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                        if (closing || !(down.position.y <= playerBottom || atTop)) return@awaitEachGesture
                        val slop = viewConfiguration.touchSlop
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var total = Offset.Zero
                        var dragging = false
                        var current = drag.value
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                            val d = ch.position - ch.previousPosition
                            total += d
                            tracker.addPosition(ch.uptimeMillis, ch.position)
                            if (!dragging) {
                                if (total.y > slop && total.y > abs(total.x) * 1.5f) dragging = true
                                else if (abs(total.x) > slop || total.y < -slop) return@awaitEachGesture
                            }
                            if (dragging) {
                                ch.consume()
                                current = (current + d.y).coerceAtLeast(0f)
                                val target = current
                                scope.launch { drag.snapTo(target) }
                            }
                        }
                        if (dragging) {
                            val vy = tracker.calculateVelocity().y
                            if (current > heightPx * 0.3f || vy > 1800f) close()
                            else scope.launch { drag.animateTo(0f, spring(dampingRatio = 0.8f)) }
                        }
                    }
                }
                .graphicsLayer {
                    translationY = drag.value
                    val sc = 1f - 0.1f * progress
                    scaleX = sc; scaleY = sc
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    shape = RoundedCornerShape((24 * progress).dp)
                    clip = progress > 0f
                }
        ) {
        Scaffold(topBar = {
            TopAppBar(
                title = { Text(v.channelTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { close() }) { Icon(Icons.Filled.KeyboardArrowDown, tr("Close", "மூடு")) } },
            )
        }) { pad ->
            Column(Modifier.padding(pad).fillMaxSize()) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)
                    .onGloballyPositioned { playerBottom = it.boundsInRoot().bottom }) {
                    key(id) {
                        YouTubePlayer(id, Modifier.fillMaxSize(),
                            onFullscreen = { view, exit -> fsView = view; fsExit = exit },
                            onError = { failed = true })
                    }
                    if (failed) {
                        Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)).padding(16.dp),
                            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("This video can't play inside the app.", "இந்த வீடியோ செயலிக்குள் இயங்காது."), color = Color.White)
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { openInYouTube(ctx, v) }) {
                                Icon(Icons.Filled.OpenInNew, null); Spacer(Modifier.width(6.dp)); Text(tr("Watch on YouTube", "YouTube-இல் பார்"))
                            }
                        }
                    }
                }
                val more = all.filter { it.channelKey == v.channelKey && it.id != id }.take(12)
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
                    item {
                        Column(Modifier.padding(16.dp)) {
                            Text(v.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(relativeTime(v, s.lang) + "  ·  " + v.category.icon + " " + v.category.label(s.lang),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilledTonalButton(onClick = { onTakeNotes(v) }) {
                                        Icon(Icons.Filled.EditNote, null); Spacer(Modifier.width(6.dp)); Text(tr("Take notes", "குறிப்பு எடு"))
                                    }
                                }
                                item {
                                    FilledTonalButton(onClick = { state.videos.toggleSaved(v.id) }) {
                                        Icon(if (v.id in saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, null)
                                        Spacer(Modifier.width(6.dp)); Text(if (v.id in saved) tr("Saved", "சேமித்தது") else tr("Save", "சேமி"))
                                    }
                                }
                                item {
                                    FilledTonalButton(onClick = { shareText(ctx, v.title + "\n" + v.watchUrl) }) {
                                        Icon(Icons.Filled.Share, null); Spacer(Modifier.width(6.dp)); Text(tr("Share", "பகிர்"))
                                    }
                                }
                                item {
                                    FilledTonalButton(onClick = { openInYouTube(ctx, v) }) {
                                        Icon(Icons.Filled.OpenInNew, null); Spacer(Modifier.width(6.dp)); Text("YouTube")
                                    }
                                }
                            }
                            if (v.description.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Card(Modifier.fillMaxWidth().clickable { expanded = !expanded }) {
                                    Text(v.description.trim(), Modifier.padding(12.dp), maxLines = if (expanded) Int.MAX_VALUE else 4,
                                        overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(tr("If the video doesn't play here, the channel may not allow it in other apps — tap YouTube to watch it there.",
                                    "வீடியோ இங்கே இயங்கவில்லை என்றால், அந்தச் சேனல் பிற செயலிகளில் அனுமதிக்காமல் இருக்கலாம் — YouTube-ஐத் தொட்டு அங்கே பாருங்கள்."),
                                Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (more.isNotEmpty()) item {
                        Text(tr("More from ", "மேலும் · ") + v.channelTitle, Modifier.padding(start = 16.dp, bottom = 6.dp),
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    items(more, key = { it.id }) { m ->
                        VideoRow(m, s.lang, m.id in saved, m.id in state.videos.watched.value, onClick = { onOpen(m.id) },
                            onSave = { state.videos.toggleSaved(m.id) })
                    }
                }
            }
        }
        }
        // Full-screen video (from the player's own fullscreen button), in landscape.
        val full = fsView
        if (full != null) {
            ImmersiveEffect(true)
            DisposableEffect(full) {
                val act = ctx.findActivity()
                act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                onDispose { act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
            }
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                key(full) { AndroidView(factory = { full }, modifier = Modifier.fillMaxSize()) }
            }
        }
    }
}

/** "Videos | My notes" inside the Sermons tab. */
@Composable
fun SermonsScreen(state: AppState, s: Settings, onOpenVideo: (String) -> Unit, onEditNote: (com.biblewordings.app.data.Note) -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
            SegmentedButton(page == 0, { page = 0 }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("▶ " + tr("Videos", "வீடியோக்கள்")) }
            SegmentedButton(page == 1, { page = 1 }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("📝 " + tr("My notes", "என் குறிப்புகள்")) }
        }
        Box(Modifier.weight(1f)) {
            if (page == 0) VideosScreen(state, s, onOpenVideo) else NotesScreen(state, s, onEditNote)
        }
    }
}
