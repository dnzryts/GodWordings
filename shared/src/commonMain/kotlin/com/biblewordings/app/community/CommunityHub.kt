package com.biblewordings.app.community

import com.biblewordings.app.data.resText
import com.biblewordings.app.platform.AppFiles
import io.ktor.client.HttpClient
import io.ktor.http.contentType
import io.ktor.client.request.setBody
import io.ktor.client.request.header
import io.ktor.client.request.post
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/** Keeps the signed-in session in the app's files. */
private object FileSessionStore : SessionStore {
    private const val FILE = "community_session.json"
    override fun load(): Session? = runCatching {
        AppFiles.read(FILE)?.let { FireJson.decodeFromString(Session.serializer(), it) }
    }.getOrNull()
    override fun save(s: Session?) {
        if (s == null) AppFiles.delete(FILE) else AppFiles.write(FILE, FireJson.encodeToString(Session.serializer(), s))
    }
}

/** Encryption keys in the app's private files, one per account (e2e_<uid>.json). */
private object FileKeyStore : KeyStore {
    override fun load(uid: String): E2EKey? = runCatching {
        AppFiles.read("e2e_$uid.json")?.let { FireJson.decodeFromString(E2EKey.serializer(), it) }
    }.getOrNull()
    override fun save(uid: String, key: E2EKey) = AppFiles.write("e2e_$uid.json", FireJson.encodeToString(E2EKey.serializer(), key))
}

@Serializable
private data class HubState(val currentChurch: String = "", val lastAlertCheck: String = "")

/**
 * The app's single connection to the church community: config, session, the churches
 * you belong to and which one is selected. Screens observe [churches] and [current].
 */
object CommunityHub {
    private const val STATE_FILE = "community_state.json"
    private val http by lazy { HttpClient() }

    var config: FirebaseConfig? = null
        private set
    var client: Community? = null
        private set

    private val _signedIn = MutableStateFlow(false)
    val signedIn: StateFlow<Boolean> = _signedIn
    private val _churches = MutableStateFlow<List<MyChurch>?>(null)
    /** null until loaded. */
    val churches: StateFlow<List<MyChurch>?> = _churches
    private val _current = MutableStateFlow<MyChurch?>(null)
    val current: StateFlow<MyChurch?> = _current

    private var state = HubState()

    /** Reads files/firebase.json; without it the Church features show "not set up". */
    suspend fun init(): Community? {
        if (client != null) return client
        val cfg = config ?: runCatching { FireJson.decodeFromString(FirebaseConfig.serializer(), resText("firebase.json")) }.getOrNull()
            ?.takeIf { it.apiKey.isNotBlank() && it.projectId.isNotBlank() } ?: return null
        config = cfg
        val auth = FireAuth(cfg, http, FileSessionStore)
        client = Community(auth, FireStore(cfg, http, auth), FileKeyStore).also { c ->
            if (cfg.pushUrl.isNotBlank()) c.onPosted = { kind, path -> notifyPush(cfg.pushUrl, kind, path) }
        }
        state = runCatching { AppFiles.read(STATE_FILE)?.let { FireJson.decodeFromString(HubState.serializer(), it) } }.getOrNull() ?: HubState()
        _signedIn.value = auth.session != null
        return client
    }

    private fun saveState() = AppFiles.write(STATE_FILE, FireJson.encodeToString(HubState.serializer(), state))

    fun onSignedIn() {
        _signedIn.value = client?.signedIn == true
        if (state.lastAlertCheck.isEmpty()) { state = state.copy(lastAlertCheck = Clock.System.now().toString()); saveState() }
    }

    fun signOut() {
        client?.auth?.signOut()
        _signedIn.value = false
        _churches.value = null
        _current.value = null
        state = HubState(); saveState()
    }

    suspend fun refresh() {
        val c = client ?: return
        if (!c.signedIn) return
        val list = c.myChurches()
        _churches.value = list
        syncSettings(list)
        val pick = list.firstOrNull { it.church.id == state.currentChurch } ?: list.firstOrNull()
        _current.value = pick
        if (pick != null && pick.church.id != state.currentChurch) select(pick)
    }

    fun select(mc: MyChurch) {
        _current.value = mc
        state = state.copy(currentChurch = mc.church.id); saveState()
    }

    fun added(mc: MyChurch) {
        _churches.value = (_churches.value.orEmpty().filter { it.church.id != mc.church.id } + mc)
        select(mc)
        syncSettings(_churches.value.orEmpty())
    }

    private val syncScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)

    /** Asks the push service to tell the right people about what was just saved (in the background). */
    private fun notifyPush(base: String, kind: String, path: String) {
        val c = client ?: return
        syncScope.launch {
            runCatching {
                val token = c.auth.token()
                http.post(base.trimEnd('/') + "/notify") {
                    header("Authorization", "Bearer $token")
                    contentType(io.ktor.http.ContentType.Application.Json)
                    setBody("""{"kind":"$kind","path":"$path"}""")
                }
            }
        }
    }

    /** Saves this phone's push address on your member record in each of your churches. */
    suspend fun savePushToken(token: String) {
        val c = client ?: return
        for (mc in _churches.value.orEmpty()) runCatching { c.savePushToken(mc.church.id, token) }
    }

    /** Puts each church's service times and YouTube channels on this phone (in the background). */
    private fun syncSettings(list: List<MyChurch>) {
        syncScope.launch { runCatching { ChurchSync.apply(list.map { it.church }) } }
    }

    /** New posts since the last check (for notifications); moves the checkpoint forward. */
    suspend fun newAlerts(): List<Alert> {
        val c = init() ?: return emptyList()
        if (!c.signedIn) return emptyList()
        val since = state.lastAlertCheck.takeIf { it.isNotEmpty() }?.let { runCatching { Instant.parse(it) }.getOrNull() }
            ?: Clock.System.now()
        val now = Clock.System.now()
        val alerts = c.alerts(since)
        state = state.copy(lastAlertCheck = (alerts.maxOfOrNull { it.at }?.takeIf { it > now } ?: now).toString())
        saveState()
        return alerts
    }
}
