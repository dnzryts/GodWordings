package com.biblewordings.app.call

import androidx.compose.ui.text.style.TextAlign
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.biblewordings.app.BuildConfig
import com.biblewordings.app.call.token.RtcTokenBuilder2
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import io.agora.rtc2.video.VideoCanvas

private val CallBg = Color(0xFF0B1420)
private val Tile = Color(0xFF1B2A3A)

/** Holds one Agora engine for the life of the call screen and mirrors its events as Compose state. */
private class CallState(ctx: Context, private val appId: String, private val video: Boolean) {
    private var channelName = ""
    private var myUid = 0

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

    private val handler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) { main.post { joined = true } }
        override fun onTokenPrivilegeWillExpire(expiring: String?) { this@CallState.token()?.let { engine?.renewToken(it) } }
        override fun onUserJoined(uid: Int, elapsed: Int) { main.post { if (uid !in remote) remote.add(uid) } }
        override fun onUserOffline(uid: Int, reason: Int) { main.post { remote.remove(uid); videoOn.remove(uid); speaking.remove(uid) } }
        override fun onRemoteVideoStateChanged(uid: Int, state: Int, reason: Int, elapsed: Int) {
            main.post { videoOn[uid] = state == Constants.REMOTE_VIDEO_STATE_DECODING || state == Constants.REMOTE_VIDEO_STATE_STARTING }
        }
        override fun onAudioVolumeIndication(speakers: Array<out AudioVolumeInfo>?, totalVolume: Int) {
            val loud = speakers.orEmpty().filter { it.volume > 25 }.map { it.uid }.toSet()
            main.post {
                (speaking.keys + loud).forEach { u -> speaking[u] = u in loud }
            }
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

    fun join(channel: String, uid: Int) {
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
    }

    fun release() {
        engine?.let { it.stopPreview(); it.leaveChannel() }
        RtcEngine.destroy()
    }
}

/** Full-screen audio or video call. */
@Composable
fun AgoraCallScreen(
    appId: String, channel: String, title: String, participant: Int, video: Boolean,
    names: Map<Int, String>, myName: String, canEndForAll: Boolean,
    onLeave: () -> Unit, onEndForAll: () -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val state = remember(channel) { CallState(ctx, appId, video) }
    var micOn by remember { mutableStateOf(true) }
    var camOn by remember { mutableStateOf(video) }
    var speaker by remember { mutableStateOf(video) }
    var confirmEnd by remember { mutableStateOf(false) }

    DisposableEffect(channel) {
        state.join(channel, participant)
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false; state.release() }
    }

    fun nameOf(uid: Int) = names[uid]?.takeIf { it.isNotBlank() } ?: "…"
    val people = listOf(participant) + state.remote

    Box(Modifier.fillMaxSize().background(CallBg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Header
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (title.isNotBlank()) Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center)
                Text(
                    if (!state.joined) "Connecting…" else if (state.remote.isEmpty()) "Waiting for others to join…"
                    else "${people.size} in call",
                    color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge,
                )
                state.error?.let { Text(it, color = Color(0xFFFF9A9A), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp)) }
            }

            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp)) {
                if (video && state.engine != null) {
                    val cols = if (people.size <= 2) 1 else 2
                    LazyVerticalGrid(GridCells.Fixed(cols), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(people, key = { it }) { uid ->
                            val mine = uid == participant
                            val showVideo = if (mine) camOn else state.videoOn[uid] == true
                            VideoTile(
                                engine = state.engine, uid = uid, local = mine, showVideo = showVideo,
                                name = if (mine) "$myName (you)" else nameOf(uid),
                                speaking = state.speaking[if (mine) 0 else uid] == true,
                                tall = people.size <= 2,
                            )
                        }
                    }
                } else {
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

            // Controls
            Row(
                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
            ) {
                CallButton(if (micOn) Icons.Filled.Mic else Icons.Filled.MicOff, if (micOn) "Mute" else "Unmute", active = micOn) {
                    micOn = !micOn; state.engine?.muteLocalAudioStream(!micOn)
                }
                if (video) {
                    CallButton(if (camOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff, "Camera", active = camOn) {
                        camOn = !camOn
                        state.engine?.muteLocalVideoStream(!camOn)
                        if (camOn) state.engine?.startPreview() else state.engine?.stopPreview()
                    }
                    CallButton(Icons.Filled.Cameraswitch, "Flip", active = true) { state.engine?.switchCamera() }
                }
                CallButton(if (speaker) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.Hearing, if (speaker) "Speaker" else "Earpiece", active = speaker) {
                    speaker = !speaker; state.engine?.setEnableSpeakerphone(speaker)
                }
                FilledIconButton(
                    onClick = { if (canEndForAll) confirmEnd = true else onLeave() },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFE53935), contentColor = Color.White),
                    modifier = Modifier.size(64.dp),
                ) { Icon(Icons.Filled.CallEnd, "Leave", modifier = Modifier.size(30.dp)) }
            }
        }
    }

    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text("Leave the call?") },
        text = { Text("You can leave and let others continue, or end the call for everyone.") },
        confirmButton = { TextButton(onClick = { confirmEnd = false; onEndForAll() }) { Text("End for everyone", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmEnd = false; onLeave() }) { Text("Just leave") } },
    )
}

@Composable
private fun VideoTile(engine: RtcEngine, uid: Int, local: Boolean, showVideo: Boolean, name: String, speaking: Boolean, tall: Boolean) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(if (tall) 0.8f else 0.75f).clip(RoundedCornerShape(20.dp)).background(Tile)
            .border(if (speaking) 3.dp else 0.dp, if (speaking) Color(0xFF7FD6C0) else Color.Transparent, RoundedCornerShape(20.dp)),
    ) {
        if (showVideo) AndroidView(
            factory = { c ->
                SurfaceView(c).also { sv ->
                    if (local) { sv.setZOrderMediaOverlay(true); engine.setupLocalVideo(VideoCanvas(sv, VideoCanvas.RENDER_MODE_HIDDEN, 0)) }
                    else engine.setupRemoteVideo(VideoCanvas(sv, VideoCanvas.RENDER_MODE_HIDDEN, uid))
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) else Avatar(name, 72, Modifier.align(Alignment.Center))
        Text(
            name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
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
