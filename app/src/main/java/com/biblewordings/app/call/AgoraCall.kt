package com.biblewordings.app.call

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.biblewordings.app.BuildConfig
import com.biblewordings.app.call.token.RtcTokenBuilder2
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.DataStreamConfig
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import io.agora.rtc2.ScreenCaptureParameters
import io.agora.rtc2.video.VideoCanvas
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.roundToInt

private val CallBg = Color(0xFF0B1420)
private val Tile = Color(0xFF1B2A3A)

/** A verse someone shared in the call. */
private data class SharedVerse(val ref: String, val text: String, val by: String)

/** Holds one Agora engine for the life of the call screen and mirrors its events as Compose state. */
private class CallState(private val ctx: Context, private val appId: String, private val video: Boolean) {
    private var channelName = ""
    private var myUid = 0
    var myName = ""

    /** A call token for this channel and person (null when the build has no App Certificate). */
    fun token(): String? {
        val cert = BuildConfig.AGORA_APP_CERTIFICATE
        if (cert.isBlank()) return null
        return runCatching {
            RtcTokenBuilder2().buildTokenWithUid(appId, cert, channelName, myUid, RtcTokenBuilder2.Role.ROLE_PUBLISHER, 24 * 3600, 24 * 3600)
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private val main = Handler(Looper.getMainLooper())
    val remote = mutableStateListOf<Int>()
    val videoOn = mutableStateMapOf<Int, Boolean>()
    val speaking = mutableStateMapOf<Int, Boolean>()
    var joined by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    /** The verse on screen (shared by anyone), and whether I shared it (so I re-send it to people who join later). */
    var verse by mutableStateOf<SharedVerse?>(null)
    private var verseIsMine = false
    /** Who is sharing their screen: another person's id, or my own share. */
    var remoteSharer by mutableStateOf<Int?>(null)
    var sharingMine by mutableStateOf(false)

    private val handler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) { main.post { joined = true } }
        override fun onTokenPrivilegeWillExpire(expiring: String?) { this@CallState.token()?.let { engine?.renewToken(it) } }
        override fun onUserJoined(uid: Int, elapsed: Int) {
            main.post {
                if (uid !in remote) remote.add(uid)
                // Bring the newcomer up to date.
                if (verseIsMine) verse?.let { sendVerse(it) }
                if (sharingMine) sendScreen(true)
            }
        }
        override fun onUserOffline(uid: Int, reason: Int) {
            main.post { remote.remove(uid); videoOn.remove(uid); speaking.remove(uid); if (remoteSharer == uid) remoteSharer = null }
        }
        override fun onRemoteVideoStateChanged(uid: Int, state: Int, reason: Int, elapsed: Int) {
            main.post { videoOn[uid] = state == Constants.REMOTE_VIDEO_STATE_DECODING || state == Constants.REMOTE_VIDEO_STATE_STARTING }
        }
        override fun onAudioVolumeIndication(speakers: Array<out AudioVolumeInfo>?, totalVolume: Int) {
            val loud = speakers.orEmpty().filter { it.volume > 25 }.map { it.uid }.toSet()
            main.post { (speaking.keys + loud).forEach { u -> speaking[u] = u in loud } }
        }
        override fun onStreamMessage(uid: Int, streamId: Int, data: ByteArray?) {
            val o = runCatching { JSONObject(String(data ?: return, Charsets.UTF_8)) }.getOrNull() ?: return
            main.post {
                when (o.optString("k")) {
                    "verse" -> { verse = SharedVerse(o.optString("r"), o.optString("t"), o.optString("n")); verseIsMine = false }
                    "screen" -> remoteSharer = if (o.optBoolean("on")) uid else if (remoteSharer == uid) null else remoteSharer
                }
            }
        }
        override fun onLocalVideoStateChanged(source: Constants.VideoSourceType?, state: Int, reason: Int) {
            // The person declined the screen-capture prompt, or capture stopped.
            if (source == Constants.VideoSourceType.VIDEO_SOURCE_SCREEN_PRIMARY &&
                (state == Constants.LOCAL_VIDEO_STREAM_STATE_FAILED || state == Constants.LOCAL_VIDEO_STREAM_STATE_STOPPED)
            ) main.post { if (sharingMine) stopScreenShare(cameraOn = video) }
        }
        override fun onError(err: Int) {
            main.post {
                error = when (err) {
                    Constants.ERR_INVALID_APP_ID -> "Calls are not set up correctly (App ID)."
                    Constants.ERR_INVALID_TOKEN, Constants.ERR_TOKEN_EXPIRED ->
                        if (BuildConfig.AGORA_APP_CERTIFICATE.isBlank()) "Calls can't connect yet: the call service needs a security token. The app developer needs to finish setting up calls."
                        else "The call service didn't accept this app's security token. The app developer should check the Agora App Certificate."
                    else -> null
                } ?: error
            }
        }
    }

    val engine: RtcEngine? = runCatching {
        // Named explicitly: inside apply{}, a bare "appId" can resolve to the config object's own (empty) value.
        val id = this@CallState.appId.trim()
        RtcEngine.create(RtcEngineConfig().also { it.mContext = ctx.applicationContext; it.mAppId = id; it.mEventHandler = handler })
    }.onFailure {
        error = if (it.message.orEmpty().contains("101")) "Calls are switched off: the call service didn't recognise this app's Agora App ID."
            else "Couldn't start the call: ${it.message}"
    }.getOrNull()

    fun join(channel: String, uid: Int, title: String) {
        val e = engine ?: return
        channelName = channel; myUid = uid
        e.enableAudioVolumeIndication(400, 3, true)
        if (video) { e.enableVideo(); e.startPreview() } else e.disableVideo()
        val opts = ChannelMediaOptions().apply {
            channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
            clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
            publishMicrophoneTrack = true
            publishCameraTrack = video
            autoSubscribeAudio = true
            autoSubscribeVideo = video
        }
        e.setDefaultAudioRoutetoSpeakerphone(video)
        val r = e.joinChannel(token(), channel, uid, opts)
        if (r < 0) error = "Couldn't join the call (code $r)."
        CallService.start(ctx, title)
    }

    // ---- messages to everyone in the call (verses, screen-share on/off)
    private var stream = -1
    private fun send(json: JSONObject): Boolean {
        val e = engine ?: return false
        if (stream < 0) stream = e.createDataStream(DataStreamConfig().apply { ordered = true; syncWithAudio = false })
        if (stream < 0) return false
        val bytes = json.toString().toByteArray(Charsets.UTF_8)
        if (bytes.size > 1000) return false
        return e.sendStreamMessage(stream, bytes) == 0
    }

    private fun sendVerse(v: SharedVerse) {
        // A message can carry about 1 KB: shorten long passages (Tamil letters take 3 bytes each).
        var text = v.text
        while (true) {
            val o = JSONObject().put("k", "verse").put("r", v.ref).put("t", text).put("n", v.by)
            if (o.toString().toByteArray(Charsets.UTF_8).size <= 1000 || text.length < 20) { send(o); return }
            text = text.take((text.length * 0.85).toInt()).trimEnd() + "…"
        }
    }

    fun shareVerse(ref: String, text: String) {
        val v = SharedVerse(ref, text, myName)
        verse = v; verseIsMine = true
        sendVerse(v)
    }

    private fun sendScreen(on: Boolean) = send(JSONObject().put("k", "screen").put("on", on).put("n", myName))

    /** Shares this phone's screen with everyone (video calls). Android asks the person first. */
    fun startScreenShare() {
        val e = engine ?: return
        val p = ScreenCaptureParameters().apply {
            captureVideo = true
            captureAudio = false
            videoCaptureParameters.width = 720
            videoCaptureParameters.height = 1280
            videoCaptureParameters.framerate = 10
        }
        val r = e.startScreenCapture(p)
        if (r < 0) { error = "Couldn't share the screen (code $r)."; return }
        e.updateChannelMediaOptions(ChannelMediaOptions().apply { publishCameraTrack = false; publishScreenCaptureVideo = true })
        sharingMine = true
        sendScreen(true)
    }

    fun stopScreenShare(cameraOn: Boolean) {
        val e = engine ?: return
        runCatching { e.stopScreenCapture() }
        e.updateChannelMediaOptions(ChannelMediaOptions().apply { publishScreenCaptureVideo = false; publishCameraTrack = video && cameraOn })
        sharingMine = false
        sendScreen(false)
    }

    fun release() {
        CallService.stop(ctx)
        engine?.let { if (sharingMine) runCatching { it.stopScreenCapture() }; it.stopPreview(); it.leaveChannel() }
        RtcEngine.destroy()
    }
}

/** Full-screen audio or video call, laid out like WhatsApp: the other person full screen, you in a small corner window. */
@Composable
fun AgoraCallScreen(
    appId: String, channel: String, title: String, participant: Int, video: Boolean,
    names: Map<Int, String>, myName: String, canEndForAll: Boolean,
    onLeave: () -> Unit, onEndForAll: () -> Unit,
    versePicker: @Composable (onPick: (ref: String, text: String) -> Unit, onDismiss: () -> Unit) -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val state = remember(channel) { CallState(ctx, appId, video).also { it.myName = myName } }
    var micOn by remember { mutableStateOf(true) }
    var camOn by remember { mutableStateOf(video) }
    var speaker by remember { mutableStateOf(video) }
    var confirmEnd by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var swapped by remember { mutableStateOf(false) }
    var verseHidden by remember { mutableStateOf<SharedVerse?>(null) }

    DisposableEffect(channel) {
        state.join(channel, participant, title)
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false; state.release() }
    }

    fun nameOf(uid: Int) = names[uid]?.takeIf { it.isNotBlank() } ?: "…"
    val people = listOf(participant) + state.remote
    val videoMode = video && state.engine != null

    // In video calls the controls fade away after a few seconds; tap the screen to bring them back.
    LaunchedEffect(showControls, videoMode, state.remote.size) {
        if (showControls && videoMode && state.remote.isNotEmpty()) { delay(6_000); showControls = false }
    }

    Box(Modifier.fillMaxSize().background(CallBg).pointerInput(Unit) { detectTapGestures { showControls = !showControls } }) {
        if (videoMode) {
            VideoStage(
                state = state, me = participant, camOn = camOn, swapped = swapped, onSwap = { swapped = !swapped },
                nameOf = ::nameOf, myName = myName, controlsShown = showControls,
            )
        } else {
            Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 110.dp, bottom = 120.dp)) {
                LazyVerticalGrid(GridCells.Fixed(if (people.size <= 4) 2 else 3), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    items(people, key = { it }) { uid ->
                        val mine = uid == participant
                        VoiceTile(
                            name = if (mine) "$myName (you)" else nameOf(uid),
                            speaking = state.speaking[if (mine) 0 else uid] == true,
                            muted = mine && !micOn,
                        )
                    }
                }
            }
        }

        // Header: title and status, over a soft shade so it reads on top of video.
        AnimatedVisibility(showControls || !videoMode, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                    .statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (title.isNotBlank()) Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Text(
                    when {
                        !state.joined -> "Connecting…"
                        state.remote.isEmpty() -> "Waiting for others to join…"
                        state.sharingMine -> "You're sharing your screen"
                        state.remoteSharer != null -> nameOf(state.remoteSharer!!) + " is sharing their screen"
                        else -> "${people.size} in call"
                    },
                    color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge,
                )
                state.error?.let { Text(it, color = Color(0xFFFF9A9A), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
            }
        }

        // A shared verse, on everyone's screen until they close it.
        val v = state.verse
        if (v != null && v != verseHidden) VerseCard(v, Modifier.align(Alignment.Center).padding(horizontal = 20.dp)) { verseHidden = v }

        // Controls, floating at the bottom.
        AnimatedVisibility(showControls || !videoMode, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
                    .navigationBarsPadding().padding(top = 24.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(Icons.AutoMirrored.Filled.MenuBook, "Share verse") { picking = true }
                    if (videoMode) {
                        if (state.sharingMine) Pill(Icons.Filled.StopScreenShare, "Stop sharing", danger = true) { state.stopScreenShare(camOn) }
                        else Pill(Icons.Filled.ScreenShare, "Share screen") { state.startScreenShare() }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.padding(horizontal = 14.dp).clip(RoundedCornerShape(36.dp)).background(Color(0xCC1B2A3A)).padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundButton(if (micOn) Icons.Filled.Mic else Icons.Filled.MicOff, if (micOn) "Mute" else "Unmute", on = micOn) {
                        micOn = !micOn; state.engine?.muteLocalAudioStream(!micOn)
                    }
                    if (videoMode) {
                        RoundButton(if (camOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff, "Camera", on = camOn) {
                            camOn = !camOn
                            state.engine?.muteLocalVideoStream(!camOn)
                            if (camOn) state.engine?.startPreview() else state.engine?.stopPreview()
                        }
                        RoundButton(Icons.Filled.Cameraswitch, "Flip camera", on = true) { state.engine?.switchCamera() }
                    }
                    RoundButton(if (speaker) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.Hearing, if (speaker) "Speaker" else "Earpiece", on = speaker) {
                        speaker = !speaker; state.engine?.setEnableSpeakerphone(speaker)
                    }
                    FilledIconButton(
                        onClick = { if (canEndForAll) confirmEnd = true else onLeave() },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFE53935), contentColor = Color.White),
                        modifier = Modifier.size(56.dp),
                    ) { Icon(Icons.Filled.CallEnd, "Leave", modifier = Modifier.size(28.dp)) }
                }
            }
        }
    }

    if (picking) versePicker({ ref, text -> picking = false; state.shareVerse(ref, text) }, { picking = false })

    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text("Leave the call?") },
        text = { Text("You can leave and let others continue, or end the call for everyone.") },
        confirmButton = { TextButton(onClick = { confirmEnd = false; onEndForAll() }) { Text("End for everyone", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmEnd = false; onLeave() }) { Text("Just leave") } },
    )
}

/**
 * Video layout:
 * - someone sharing their screen: the screen fills the view (whole screen visible), you in the corner;
 * - two people: the other person full screen, you in a small window you can drag, tap to swap;
 * - three: one on top, two below; four: a 2×2 grid; more: a scrolling grid.
 */
@Composable
private fun VideoStage(
    state: CallState, me: Int, camOn: Boolean, swapped: Boolean, onSwap: () -> Unit,
    nameOf: (Int) -> String, myName: String, controlsShown: Boolean,
) {
    val engine = state.engine ?: return
    val remote = state.remote.toList()
    val sharer = state.remoteSharer?.takeIf { it in remote }

    @Composable
    fun Person(uid: Int, modifier: Modifier, fit: Boolean = false, label: Boolean = true) {
        val mine = uid == me
        val show = if (mine) camOn && !state.sharingMine else state.videoOn[uid] == true
        val name = if (mine) "$myName (you)" else nameOf(uid)
        Box(modifier.background(Tile)) {
            if (show) VideoSurface(engine, if (mine) 0 else uid, mine, fit, Modifier.fillMaxSize())
            else Avatar(name, 72, Modifier.align(Alignment.Center))
            if (label) Text(
                name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }

    when {
        sharer != null || remote.size <= 1 -> {
            val other = sharer ?: remote.firstOrNull()
            val main = if (other == null || swapped) me else other
            val small = if (other == null) null else if (swapped) other else me
            Box(Modifier.fillMaxSize()) {
                Person(main, Modifier.fillMaxSize(), fit = main == sharer, label = false)
                if (small != null) Pip(controlsShown) { mod -> Person(small, mod.clickable(onClick = onSwap), label = false) }
            }
        }
        remote.size == 2 -> Column(Modifier.fillMaxSize()) {
            Person(remote[0], Modifier.weight(1f).fillMaxWidth())
            Row(Modifier.weight(1f).fillMaxWidth()) {
                Person(remote[1], Modifier.weight(1f).fillMaxHeight())
                Person(me, Modifier.weight(1f).fillMaxHeight())
            }
        }
        remote.size == 3 -> Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f)) { Person(remote[0], Modifier.weight(1f).fillMaxHeight()); Person(remote[1], Modifier.weight(1f).fillMaxHeight()) }
            Row(Modifier.weight(1f)) { Person(remote[2], Modifier.weight(1f).fillMaxHeight()); Person(me, Modifier.weight(1f).fillMaxHeight()) }
        }
        else -> LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize().statusBarsPadding()) {
            items(remote + me, key = { it }) { uid -> Person(uid, Modifier.fillMaxWidth().aspectRatio(0.75f)) }
        }
    }
}

/** The small corner window you can drag around (like WhatsApp). */
@Composable
private fun BoxScope.Pip(controlsShown: Boolean, content: @Composable (Modifier) -> Unit) {
    val density = LocalDensity.current
    var offset by remember { mutableStateOf(Offset.Zero) }
    var area by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val w = with(density) { 112.dp.toPx() }; val h = with(density) { 160.dp.toPx() }; val m = with(density) { 14.dp.toPx() }
    val top = with(density) { (if (controlsShown) 110.dp else 40.dp).toPx() }
    Box(Modifier.matchParentSize().onSizeChanged { area = it }.statusBarsPadding()) {
        Box(
            Modifier
                .offset { IntOffset((area.width - w - m + offset.x).roundToInt(), (top + offset.y).roundToInt()) }
                .size(112.dp, 160.dp).clip(RoundedCornerShape(14.dp))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                .pointerInput(area) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        val nx = (offset.x + drag.x).coerceIn(-(area.width - w - 2 * m), 0f)
                        val ny = (offset.y + drag.y).coerceIn(-top + m, area.height - h - top - m)
                        offset = Offset(nx, ny)
                    }
                },
        ) { content(Modifier.fillMaxSize()) }
    }
}

/** Video for one person. TextureView keeps overlapping windows (corner picture, controls) drawn in the right order. */
@Composable
private fun VideoSurface(engine: RtcEngine, uid: Int, local: Boolean, fit: Boolean, modifier: Modifier) {
    key(uid, local, fit) {
        AndroidView(
            factory = { c ->
                TextureView(c).also { tv ->
                    val canvas = VideoCanvas(tv, if (fit) VideoCanvas.RENDER_MODE_FIT else VideoCanvas.RENDER_MODE_HIDDEN, uid)
                    if (local) engine.setupLocalVideo(canvas) else engine.setupRemoteVideo(canvas)
                }
            },
            modifier = modifier,
        )
    }
}

@Composable
private fun VerseCard(v: SharedVerse, modifier: Modifier, onClose: () -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xF01B2A3A))
            .border(1.dp, Color(0xFF7FD6C0).copy(alpha = 0.5f), RoundedCornerShape(22.dp))
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = Color(0xFF7FD6C0), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(v.ref, color = Color(0xFF7FD6C0), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = Color.White.copy(alpha = 0.8f)) }
        }
        Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(end = 12.dp)) {
            Text(v.text, color = Color.White, style = MaterialTheme.typography.bodyLarge)
        }
        if (v.by.isNotBlank()) Text("Shared by ${v.by}", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Pill(icon: ImageVector, label: String, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(if (danger) Color(0xFFE53935) else Color(0xCC1B2A3A)).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (on) Color.White.copy(alpha = 0.14f) else Color.White,
            contentColor = if (on) Color.White else Color(0xFF0B1420),
        ),
        modifier = Modifier.size(50.dp),
    ) { Icon(icon, label) }
}

@Composable
private fun VoiceTile(name: String, speaking: Boolean, muted: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
        Box(
            Modifier.size(96.dp).clip(CircleShape)
                .border(if (speaking) 4.dp else 0.dp, if (speaking) Color(0xFF7FD6C0) else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Avatar(name, 88) }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (muted) { Icon(Icons.Filled.MicOff, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)) }
            Text(name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Avatar(name: String, sizeDp: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(sizeDp.dp).clip(CircleShape).background(Color(0xFF1B5E8C)), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun CallButton(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(
            onClick = onClick,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (active) Color.White.copy(alpha = 0.16f) else Color.White,
                contentColor = if (active) Color.White else Color(0xFF0B1420),
            ),
            modifier = Modifier.size(54.dp),
        ) { Icon(icon, label) }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
    }
}
