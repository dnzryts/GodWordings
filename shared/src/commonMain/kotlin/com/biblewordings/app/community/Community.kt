package com.biblewordings.app.community

import kotlinx.serialization.builtins.ListSerializer
import com.biblewordings.app.data.ChurchService
import com.biblewordings.app.data.AppJson
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes

enum class Role(val code: String) {
    PASTOR("pastor"), LEADER("leader"), MEMBER("member");
    val isLeader get() = this != MEMBER
    companion object { fun of(c: String) = entries.firstOrNull { it.code == c } ?: MEMBER }
}

data class Church(
    val id: String, val name: String, val city: String, val code: String, val ownerUid: String,
    /** Paid features are on until this time (set only by the app owner). */
    val premiumUntil: Instant? = null,
    /** End of the free trial, once the pastor has started it. */
    val trialUntil: Instant? = null,
    /** Church settings the pastor shares with every member. */
    val info: ChurchInfo = ChurchInfo(),
) {
    val isPaid: Boolean get() = (premiumUntil ?: Instant.DISTANT_PAST) > Clock.System.now()
    val inTrial: Boolean get() = !isPaid && (trialUntil ?: Instant.DISTANT_PAST) > Clock.System.now()
    /** Paid features available (paid plan or trial). */
    val isPremium: Boolean get() = isPaid || inTrial
    val trialUsed: Boolean get() = trialUntil != null
    /** Whole days left in the trial (0 on the last day). */
    val trialDaysLeft: Int get() = trialUntil?.let { ((it - Clock.System.now()).inWholeHours / 24).toInt().coerceAtLeast(0) } ?: 0
}

/** A YouTube channel or playlist the church shares with its members. */
@kotlinx.serialization.Serializable
data class SharedChannel(val key: String, val title: String = "", val url: String = "")

/** The pastor's verse for one day ("2026-12-14"). */
@kotlinx.serialization.Serializable
data class DayVerse(val date: String, val ref: String, val text: String)

/** Church-level settings, set by the pastor and applied on every member's phone. */
data class ChurchInfo(
    val address: String = "", val mapUrl: String = "", val phone: String = "", val email: String = "",
    val website: String = "", val about: String = "",
    val services: List<com.biblewordings.app.data.ChurchService> = emptyList(),
    val channels: List<SharedChannel> = emptyList(),
    /** Verse of the day from the pastor: the time members get it ("06:30") and the verse for each date. */
    val verseTime: String = "",
    val verses: List<DayVerse> = emptyList(),
    /** Church logo version (0 = none) and the pastor's background pictures for verse cards (media ids). */
    val logoAt: Long = 0,
    val backgrounds: List<String> = emptyList(),
    /** Church reading plan (ReadingPlans id) and its first day ("2026-12-20"). */
    val planId: String = "",
    val planStart: String = "",
    /** Pastor's photo for verse cards (version, 0 = none) and the card design. */
    val pastorAt: Long = 0,
    val card: CardDesign = CardDesign(),
) {
    val hasContact: Boolean get() = listOf(address, mapUrl, phone, email, website, about).any { it.isNotBlank() }
}

/**
 * How the church's verse cards look. [logo]: "top" or "bottom"; [photo]: pastor photo "left", "right" or "none";
 * [lettering]: "script" (handwritten), "elegant" (italic serif) or "classic".
 */
data class CardDesign(
    val logo: String = "top", val photo: String = "right", val lettering: String = "elegant",
    /** How the pastor's photo sits on the card: "circle", "fade" (soft edges) or "cutout" (background removed). */
    val frame: String = "circle",
    /** Verse text colour: "gold", "white" or "auto" (dark on bright photos, white on dark), and bold letters. */
    val ink: String = "gold",
    val bold: Boolean = true,
)

/** A pastor's request to switch on the paid features. */
data class ActivationRequest(
    val churchId: String, val churchName: String, val city: String,
    val uid: String, val name: String, val email: String, val contact: String, val note: String,
    val requestedAt: Instant?,
)
data class Member(
    val uid: String, val name: String, val role: Role, val joinedAt: Instant?, val groups: List<String>,
    /** Public encryption key ("" when this person has encryption off). */
    val publicKey: String = "",
)
data class MyChurch(val church: Church, val me: Member)

data class Announcement(
    val id: String, val title: String, val body: String, val uid: String, val name: String,
    val createdAt: Instant?, val pinned: Boolean,
)

/** A group / cell with its regular meeting. [days] are ISO weekdays 1 = Monday … 7 = Sunday, [time] "HH:mm". */
data class Group(
    val id: String, val name: String, val description: String,
    val leaderUid: String, val leaderName: String,
    val days: List<Int>, val time: String, val place: String,
    val createdAt: Instant?,
)

data class Message(
    val id: String, val uid: String, val name: String, val text: String, val createdAt: Instant?,
    /** Sent end-to-end encrypted. */
    val encrypted: Boolean = false,
    /** Encrypted, but this phone has no key that can open it. */
    val unreadable: Boolean = false,
)

enum class RequestStatus(val code: String) {
    OPEN("open"), PRAYING("praying"), ANSWERED("answered");
    companion object { fun of(c: String) = entries.firstOrNull { it.code == c } ?: OPEN }
}

data class PrayerRequest(
    val id: String, val uid: String, val name: String, val text: String,
    val pastorOnly: Boolean, val status: RequestStatus,
    val createdAt: Instant?, val lastReplyAt: Instant?, val lastReplyFrom: String,
    val encrypted: Boolean = false, val unreadable: Boolean = false,
    /** On the church's prayer wall: every member can see it and pray. */
    val public: Boolean = false,
    val prayedCount: Int = 0,
)

/** A member's private conversation with the pastoral team; the id is the member's uid. */
data class Thread(val memberUid: String, val memberName: String, val lastText: String, val lastAt: Instant?, val lastFrom: String)

/** A scheduled prayer meeting: an outside link (Meet/Zoom/WhatsApp) or a call inside the app. */
data class Meeting(
    val id: String, val title: String, val description: String,
    val startsAt: Instant?, val durationMin: Int,
    val link: String, val inApp: Boolean, val video: Boolean,
    val groupId: String, val channel: String,
    val createdBy: String, val createdByName: String, val createdAt: Instant? = null,
)

/**
 * A live audio/video call. Church-wide when [groupId] and [threadUid] are empty, a group call
 * when [groupId] is set, or a private call with the pastoral team when [threadUid] is set.
 * [names] maps call participant ids ("u123") to names. [aliveAt] is refreshed while anyone is in it.
 */
data class Call(
    val id: String, val title: String, val channel: String, val video: Boolean,
    val groupId: String, val threadUid: String,
    val startedBy: String, val startedByName: String,
    val startedAt: Instant?, val aliveAt: Instant?, val active: Boolean,
    val names: Map<Int, String>,
) {
    /** Active and someone was in it within the last few minutes. */
    fun isLive(now: Instant) = active && (aliveAt ?: Instant.DISTANT_PAST) > now - 3.minutes
}

data class Alert(val churchId: String, val kind: Kind, val title: String, val text: String, val at: Instant) {
    enum class Kind { ANNOUNCEMENT, GROUP, REQUEST, REPLY, DIRECT, MEETING, ACTIVATION }
}

/**
 * Everything the Church tab does, on top of Firebase. Data lives under churches/{id}:
 * members, announcements, groups (+ members, messages), requests (+ replies), threads (+ messages).
 * Who may read or write what is enforced by firestore.rules on the server.
 */
class Community(val auth: FireAuth, private val db: FireStore, private val keys: KeyStore? = null) {
    val uid: String get() = auth.session?.uid ?: ""
    val signedIn: Boolean get() = auth.session != null

    /**
     * Called after something others should hear about is saved: (kind, document path).
     * The app passes it to the push service; it never blocks or fails the save.
     */
    var onPosted: ((kind: String, path: String) -> Unit)? = null
    private fun posted(kind: String, d: Doc): Doc { runCatching { onPosted?.invoke(kind, d.path) }; return d }

    /** Remembers this phone's push address on your member record in [churchId] (up to 5 phones). */
    suspend fun savePushToken(churchId: String, token: String) {
        val path = "churches/$churchId/members/$uid"
        val mine = db.get(path)?.strings("fcm").orEmpty()
        if (mine.lastOrNull() == token) return
        db.merge(path, mapOf("fcm" to (mine.filter { it != token } + token).takeLast(5)))
    }

    /** Name shown to others: the one saved with the account, else the email's first part. */
    val myName: String get() = auth.session?.let { s -> s.name.ifBlank { s.email.substringBefore('@') } } ?: ""

    private fun now() = Clock.System.now()

    // ---------------------------------------------------------------- profile & churches

    suspend fun saveProfile(name: String) {
        auth.rename(name)
        db.merge("users/$uid", mapOf("name" to name, "email" to (auth.session?.email ?: "")))
    }

    suspend fun myChurches(): List<MyChurch> {
        val ids = db.get("users/$uid")?.strings("churches") ?: emptyList()
        return ids.mapNotNull { id ->
            // Only a definite answer leaves a church out: it was deleted, or you were removed ("permission denied").
            // Anything else (no internet, a timeout, a server hiccup) is an error, so the app keeps showing your
            // church and offers to retry, instead of looking as if you'd been removed.
            val c = goneIfDenied { db.get("churches/$id") }?.let(::church) ?: return@mapNotNull null
            val m = goneIfDenied { db.get("churches/$id/members/$uid") }?.let(::member) ?: return@mapNotNull null
            MyChurch(c, m)
        }
    }

    private inline fun goneIfDenied(read: () -> Doc?): Doc? =
        try { read() } catch (e: FirebaseException) { if (e.permissionDenied || e.status == 404) null else throw e }

    private suspend fun setMyChurches(change: (List<String>) -> List<String>) {
        val ids = db.get("users/$uid")?.strings("churches") ?: emptyList()
        db.merge("users/$uid", mapOf("churches" to change(ids).distinct(), "name" to myName, "email" to (auth.session?.email ?: "")))
    }

    suspend fun createChurch(name: String, city: String): MyChurch {
        var code: String
        do { code = newCode() } while (findChurch(code) != null)
        val doc = db.create("churches", mapOf(
            "name" to name.trim(), "city" to city.trim(), "code" to code, "ownerUid" to uid, "createdAt" to now(),
        ))
        val m = db.create("churches/${doc.id}/members", memberFields(Role.PASTOR), id = uid)
        setMyChurches { it + doc.id }
        return MyChurch(church(doc), member(m))
    }

    suspend fun findChurch(code: String): Church? =
        db.query("", "churches", listOf(Where.Eq("code", code.trim().uppercase()))).firstOrNull()?.let(::church)

    suspend fun join(church: Church): MyChurch {
        val existing = runCatching { db.get("churches/${church.id}/members/$uid") }.getOrNull()?.let(::member)
        val m = existing ?: member(db.create("churches/${church.id}/members", memberFields(Role.MEMBER), id = uid))
        setMyChurches { it + church.id }
        return MyChurch(church, m)
    }

    suspend fun leave(churchId: String) {
        runCatching { db.delete("churches/$churchId/members/$uid") }
        setMyChurches { it - churchId }
    }

    suspend fun updateChurch(churchId: String, name: String, city: String) {
        db.merge("churches/$churchId", mapOf("name" to name.trim(), "city" to city.trim()))
    }

    /** Saves the church settings that every member's app picks up (pastor only). */
    suspend fun updateChurchSettings(churchId: String, name: String, city: String, info: ChurchInfo) {
        posted("settings", db.merge("churches/$churchId", mapOf(
            "name" to name.trim(), "city" to city.trim(),
            "address" to info.address.trim(), "mapUrl" to info.mapUrl.trim(), "phone" to info.phone.trim(),
            "email" to info.email.trim(), "website" to info.website.trim(), "about" to info.about.trim(),
            "services" to AppJson.encodeToString(ListSerializer(ChurchService.serializer()), info.services.map { it.copy(fromChurch = "") }),
            "channels" to AppJson.encodeToString(ListSerializer(SharedChannel.serializer()), info.channels),
            "verseTime" to info.verseTime.trim(),
            "verses" to AppJson.encodeToString(ListSerializer(DayVerse.serializer()), info.verses.sortedBy { it.date }.takeLast(60)),
            "logoAt" to info.logoAt, "backgrounds" to info.backgrounds.take(12),
            "planId" to info.planId, "planStart" to info.planStart,
            "pastorAt" to info.pastorAt, "cardLogo" to info.card.logo, "cardPhoto" to info.card.photo, "cardLettering" to info.card.lettering, "cardFrame" to info.card.frame, "cardInk" to info.card.ink, "cardBold" to info.card.bold,
            "settingsAt" to Clock.System.now(),
        )))
    }

    suspend fun members(churchId: String): List<Member> =
        db.query("churches/$churchId", "members").map(::member)
            .sortedWith(compareBy({ it.role.ordinal }, { it.name.lowercase() }))

    suspend fun setRole(churchId: String, memberUid: String, role: Role) {
        db.merge("churches/$churchId/members/$memberUid", mapOf("role" to role.code))
    }

    suspend fun removeMember(churchId: String, memberUid: String) = db.delete("churches/$churchId/members/$memberUid")

    private fun memberFields(role: Role) = mapOf(
        "name" to myName, "role" to role.code, "joinedAt" to now(), "groups" to emptyList<String>(),
        "e2eKey" to (myKey?.takeIf { it.enabled }?.publicKey ?: ""),
    )

    // ---------------------------------------------------------------- end-to-end encryption

    private val myKey: E2EKey? get() = if (uid.isEmpty()) null else keys?.load(uid)

    /** This person has encryption switched on (on this phone). */
    val e2eEnabled: Boolean get() = E2ECrypto.supported && myKey?.enabled == true
    val e2eSupported: Boolean get() = E2ECrypto.supported && keys != null

    /**
     * Turns encryption on or off for this account. On: makes a key pair (or reuses the one on this
     * phone) and shares only the public key with your churches. Off: stops others encrypting to you;
     * the private key stays on the phone so older messages can still be read.
     */
    suspend fun setE2E(enabled: Boolean) {
        val store = keys ?: return
        if (!E2ECrypto.supported) return
        var k = store.load(uid)
        if (enabled && k == null) { val (pub, priv) = E2ECrypto.newKeyPair(); k = E2EKey(pub, priv, true) }
        if (k == null) return
        k = k.copy(enabled = enabled)
        store.save(uid, k)
        val pub = if (enabled) k.publicKey else ""
        val churchIds = db.get("users/$uid")?.strings("churches") ?: emptyList()
        churchIds.forEach { cid -> runCatching { db.merge("churches/$cid/members/$uid", mapOf("e2eKey" to pub)) } }
        db.merge("users/$uid", mapOf("e2eKey" to pub))
        memberCache.clear()
    }

    private val memberCache = mutableMapOf<String, Pair<Instant, List<Member>>>()
    /** Forget cached member keys (e.g. after someone changes their encryption setting). */
    fun forgetCachedMembers() = memberCache.clear()
    private suspend fun membersCached(churchId: String): List<Member> {
        memberCache[churchId]?.let { (at, list) -> if (now() - at < 1.minutes) return list }
        return members(churchId).also { memberCache[churchId] = now() to it }
    }

    /** Who may read new messages in [parent]: group members, member + pastors, or a request's readers. */
    private suspend fun readersOf(parent: String): Pair<String, List<String>>? {
        val p = parent.split('/')
        if (p.size < 4 || p[0] != "churches") return null
        val cid = p[1]
        val list = when (p[2]) {
            "groups" -> groupMembers(cid, p[3]).map { it.first } + uid
            "threads" -> listOf(p[3]) + membersCached(cid).filter { it.role == Role.PASTOR }.map { it.uid }
            "requests" -> {
                val d = db.get(parent) ?: return null
                requestReaders(cid, d.str("uid"), d.bool("pastorOnly"))
            }
            else -> return null
        }
        return cid to list.distinct()
    }

    private suspend fun requestReaders(cid: String, ownerUid: String, pastorOnly: Boolean): List<String> =
        (listOf(ownerUid) + membersCached(cid).filter { if (pastorOnly) it.role == Role.PASTOR else it.role.isLeader }.map { it.uid }).distinct()

    /** Encryption for [readers] if you have it on and every reader has a key; else null (sent normally). */
    private suspend fun seal(cid: String, readers: List<String>, text: String): Map<String, Any?>? {
        if (!e2eEnabled) return null
        val members = membersCached(cid).associateBy { it.uid }
        val pubs = readers.associateWith { r -> if (r == uid) myKey?.publicKey else members[r]?.publicKey }
        if (pubs.values.any { it.isNullOrBlank() }) return null
        val sealed = E2ECrypto.encrypt(text, pubs.mapValues { it.value!! })
        return mapOf("v" to 1L, "epk" to sealed.epk, "iv" to sealed.iv, "ct" to sealed.ct, "keys" to sealed.keys)
    }

    /** Opens an "enc" field; null when it can't be opened on this phone. */
    @Suppress("UNCHECKED_CAST")
    private fun open(enc: Map<String, Any?>): String? {
        val k = myKey ?: return null
        val sealed = Sealed(
            enc["epk"] as? String ?: return null, enc["iv"] as? String ?: return null, enc["ct"] as? String ?: return null,
            (enc["keys"] as? Map<String, Any?>)?.mapValues { it.value as? String ?: "" } ?: return null,
        )
        return E2ECrypto.decrypt(sealed, uid, k.privateKey)
    }

    /** For the chat header: will the next message in [parent] be encrypted, and if not, who lacks a key. */
    suspend fun e2eStatus(parent: String): E2EStatus {
        if (!e2eEnabled) return E2EStatus(youEnabled = false, encrypted = false, missing = emptyList())
        val (cid, readers) = readersOf(parent) ?: return E2EStatus(true, false, emptyList())
        val members = membersCached(cid).associateBy { it.uid }
        val missing = readers.filter { it != uid && members[it]?.publicKey.isNullOrBlank() }.map { members[it]?.name ?: "?" }
        return E2EStatus(true, missing.isEmpty(), missing)
    }

    // ---------------------------------------------------------------- announcements

    suspend fun announcements(churchId: String): List<Announcement> =
        db.query("churches/$churchId", "announcements", orderBy = "createdAt", descending = true, limit = 60)
            .map(::announcement).sortedByDescending { it.pinned }

    suspend fun postAnnouncement(churchId: String, title: String, body: String, pinned: Boolean): Announcement =
        announcement(posted("announcement", db.create("churches/$churchId/announcements", mapOf(
            "title" to title.trim(), "body" to body.trim(), "uid" to uid, "name" to myName,
            "createdAt" to now(), "pinned" to pinned,
        ))))

    suspend fun setPinned(churchId: String, id: String, pinned: Boolean) {
        db.merge("churches/$churchId/announcements/$id", mapOf("pinned" to pinned))
    }

    suspend fun deleteAnnouncement(churchId: String, id: String) = db.delete("churches/$churchId/announcements/$id")

    // ---------------------------------------------------------------- groups & cells

    suspend fun groups(churchId: String): List<Group> =
        db.query("churches/$churchId", "groups").map(::group).sortedBy { it.name.lowercase() }

    suspend fun saveGroup(
        churchId: String, id: String?, name: String, description: String,
        days: List<Int>, time: String, place: String, leaderUid: String = uid, leaderName: String = myName,
    ): Group {
        val fields = mapOf(
            "name" to name.trim(), "description" to description.trim(), "leaderUid" to leaderUid, "leaderName" to leaderName,
            "days" to days.sorted(), "time" to time, "place" to place.trim(),
        )
        return if (id == null) {
            val g = group(db.create("churches/$churchId/groups", fields + ("createdAt" to now())))
            joinGroup(churchId, g.id)
            g
        } else group(db.merge("churches/$churchId/groups/$id", fields))
    }

    suspend fun deleteGroup(churchId: String, id: String) = db.delete("churches/$churchId/groups/$id")

    suspend fun joinGroup(churchId: String, groupId: String) {
        db.merge("churches/$churchId/groups/$groupId/members/$uid", mapOf("name" to myName, "joinedAt" to now()))
        updateMyGroups(churchId) { it + groupId }
    }

    suspend fun leaveGroup(churchId: String, groupId: String) {
        runCatching { db.delete("churches/$churchId/groups/$groupId/members/$uid") }
        updateMyGroups(churchId) { it - groupId }
    }

    private suspend fun updateMyGroups(churchId: String, change: (List<String>) -> List<String>) {
        val mine = db.get("churches/$churchId/members/$uid")?.strings("groups") ?: emptyList()
        db.merge("churches/$churchId/members/$uid", mapOf("groups" to change(mine).distinct()))
    }

    suspend fun groupMembers(churchId: String, groupId: String): List<Pair<String, String>> =
        db.query("churches/$churchId/groups/$groupId", "members").map { it.id to it.str("name") }.sortedBy { it.second.lowercase() }

    fun groupChat(churchId: String, groupId: String) = "churches/$churchId/groups/$groupId"

    // ---------------------------------------------------------------- messages (group chat, replies, direct)

    /** Latest messages in [parent]/[collection], oldest first; with [since] only newer ones. */
    suspend fun messages(parent: String, since: Instant? = null, collection: String = "messages"): List<Message> =
        if (since == null) db.query(parent, collection, orderBy = "createdAt", descending = true, limit = 100).map(::message).reversed()
        else db.query(parent, collection, listOf(Where.Gt("createdAt", since)), orderBy = "createdAt").map(::message)

    suspend fun send(parent: String, text: String, collection: String = "messages"): Message {
        val enc = readersOf(parent)?.let { (cid, readers) -> seal(cid, readers, text.trim()) }
        val fields = mutableMapOf<String, Any?>("uid" to uid, "name" to myName, "text" to if (enc != null) "" else text.trim(), "createdAt" to now())
        if (enc != null) fields["enc"] = enc
        val kind = when {
            collection == "replies" -> "reply"
            "/groups/" in parent -> "group"
            "/threads/" in parent -> "direct"
            else -> null
        }
        val d = db.create("$parent/$collection", fields)
        return message(if (kind != null) posted(kind, d) else d)
    }

    suspend fun deleteMessage(path: String) = db.delete(path)

    // ---------------------------------------------------------------- prayer requests to the pastor

    /** [public]: on the church's prayer wall for everyone to pray (never encrypted, never pastor-only). */
    suspend fun postRequest(churchId: String, text: String, pastorOnly: Boolean, public: Boolean = false): PrayerRequest {
        val enc = if (public) null else seal(churchId, requestReaders(churchId, uid, pastorOnly), text.trim())
        val fields = mutableMapOf<String, Any?>(
            "uid" to uid, "name" to myName, "text" to if (enc != null) "" else text.trim(), "pastorOnly" to (pastorOnly && !public),
            "status" to RequestStatus.OPEN.code, "createdAt" to now(), "public" to public, "prayedCount" to 0,
        )
        if (enc != null) fields["enc"] = enc
        return request(posted("request", db.create("churches/$churchId/requests", fields)))
    }

    suspend fun myRequests(churchId: String): List<PrayerRequest> =
        db.query("churches/$churchId", "requests", listOf(Where.Eq("uid", uid))).map(::request).sortedByDescending { it.createdAt }

    /** Requests the pastoral team can see: all for the pastor, shared ones for leaders. */
    suspend fun allRequests(churchId: String, role: Role): List<PrayerRequest> {
        val where = if (role == Role.PASTOR) emptyList() else listOf(Where.Eq("pastorOnly", false))
        return db.query("churches/$churchId", "requests", where).map(::request).sortedByDescending { it.lastReplyAt ?: it.createdAt }
    }

    suspend fun setStatus(churchId: String, id: String, status: RequestStatus) {
        db.merge("churches/$churchId/requests/$id", mapOf("status" to status.code))
    }

    suspend fun deleteRequest(churchId: String, id: String) = db.delete("churches/$churchId/requests/$id")

    fun requestPath(churchId: String, id: String) = "churches/$churchId/requests/$id"

    suspend fun reply(churchId: String, requestId: String, text: String): Message {
        val m = send(requestPath(churchId, requestId), text, "replies")
        db.merge(requestPath(churchId, requestId), mapOf("lastReplyAt" to m.createdAt, "lastReplyFrom" to uid))
        return m
    }

    // ---------------------------------------------------------------- private chat with the pastor

    fun threadPath(churchId: String, memberUid: String) = "churches/$churchId/threads/$memberUid"

    suspend fun threads(churchId: String): List<Thread> =
        db.query("churches/$churchId", "threads", orderBy = "lastAt", descending = true, limit = 100).map(::thread)

    /** Sends in a member's private thread; [memberUid] is yourself for members, the member for the pastor. */
    suspend fun sendDirect(churchId: String, memberUid: String, text: String, memberName: String? = null): Message {
        val path = threadPath(churchId, memberUid)
        val m = send(path, text)
        val f = mutableMapOf<String, Any?>("lastText" to if (m.encrypted) "🔒" else text.trim().take(120), "lastAt" to m.createdAt, "lastFrom" to uid)
        if (memberUid == uid) f["memberName"] = myName else if (memberName != null) f["memberName"] = memberName
        db.merge(path, f)
        return m
    }

    // ---------------------------------------------------------------- prayer meetings

    /** Meetings you can see: church-wide ones, your groups' ones (all of them for leaders). */
    suspend fun meetings(churchId: String, me: Member): List<Meeting> {
        val docs = if (me.role.isLeader) db.query("churches/$churchId", "meetings")
        else (listOf("") + me.groups).flatMap { g ->
            runCatching { db.query("churches/$churchId", "meetings", listOf(Where.Eq("groupId", g))) }.getOrDefault(emptyList())
        }
        return docs.map(::meeting).distinctBy { it.id }.sortedBy { it.startsAt }
    }

    /** Upcoming (or still running) meetings. */
    suspend fun upcomingMeetings(churchId: String, me: Member): List<Meeting> {
        val now = now()
        return meetings(churchId, me).filter { m ->
            val start = m.startsAt ?: return@filter false
            start + m.durationMin.coerceAtLeast(15).minutes > now
        }
    }

    suspend fun saveMeeting(
        churchId: String, id: String?, title: String, description: String, startsAt: Instant, durationMin: Int,
        link: String, inApp: Boolean, video: Boolean, groupId: String,
    ): Meeting {
        val fields = mapOf(
            "title" to title.trim(), "description" to description.trim(), "startsAt" to startsAt, "durationMin" to durationMin,
            "link" to link.trim(), "inApp" to inApp, "video" to video, "groupId" to groupId,
        )
        return if (id == null) meeting(posted("meeting", db.create("churches/$churchId/meetings", fields + mapOf(
            "channel" to newChannel(), "createdBy" to uid, "createdByName" to myName, "createdAt" to now(),
        )))) else meeting(db.merge("churches/$churchId/meetings/$id", fields))
    }

    suspend fun deleteMeeting(churchId: String, id: String) = db.delete("churches/$churchId/meetings/$id")

    // ---------------------------------------------------------------- live calls

    private fun callPath(churchId: String, id: String) = "churches/$churchId/calls/$id"

    /** Starts a call: church-wide (leaders), for a group, or privately with the pastor ([threadUid]). */
    suspend fun startCall(churchId: String, title: String, video: Boolean, groupId: String = "", threadUid: String = ""): Call =
        call(posted("call", db.create("churches/$churchId/calls", callFields(title, newChannel(), video, groupId, threadUid) + mapOf(
            "startedBy" to uid, "startedByName" to myName, "startedAt" to now(),
        ))))

    /** Opens (or re-opens) the call that belongs to an in-app meeting. */
    suspend fun meetingCall(churchId: String, m: Meeting): Call {
        val path = callPath(churchId, m.id)
        val existing = runCatching { db.get(path) }.getOrNull()
        val fields = callFields(m.title, m.channel.ifBlank { newChannel() }, m.video, m.groupId, "")
        return if (existing == null) call(posted("call", db.create("churches/$churchId/calls", fields + mapOf(
            "startedBy" to uid, "startedByName" to myName, "startedAt" to now(),
        ), id = m.id)))
        else call(posted("call", db.merge(path, mapOf("active" to true, "aliveAt" to now(), "startedBy" to uid, "startedByName" to myName, "startedAt" to now()))))
    }

    private fun callFields(title: String, channel: String, video: Boolean, groupId: String, threadUid: String) = mapOf(
        "title" to title.trim(), "channel" to channel, "video" to video, "groupId" to groupId, "threadUid" to threadUid,
        "active" to true, "aliveAt" to now(),
    )

    suspend fun getCall(churchId: String, id: String): Call? = db.get(callPath(churchId, id))?.let(::call)

    /** Says you're in the call (with your participant id) and keeps it marked live. */
    suspend fun inCall(churchId: String, id: String, participant: Int) {
        db.merge(callPath(churchId, id), mapOf("names.u$participant" to myName, "aliveAt" to now()))
    }

    suspend fun endCall(churchId: String, id: String) {
        db.merge(callPath(churchId, id), mapOf("active" to false))
    }

    /** Live calls you can join in this church. */
    suspend fun liveCalls(churchId: String, me: Member): List<Call> {
        val active = Where.Eq("active", true)
        val docs = if (me.role.isLeader) db.query("churches/$churchId", "calls", listOf(active))
        else buildList {
            runCatching { addAll(db.query("churches/$churchId", "calls", listOf(active, Where.Eq("groupId", ""), Where.Eq("threadUid", "")))) }
            me.groups.forEach { g -> runCatching { addAll(db.query("churches/$churchId", "calls", listOf(active, Where.Eq("groupId", g), Where.Eq("threadUid", "")))) } }
            runCatching { addAll(db.query("churches/$churchId", "calls", listOf(active, Where.Eq("threadUid", uid)))) }
        }
        val now = now()
        return docs.map(::call).distinctBy { it.id }.filter { it.isLive(now) }.sortedByDescending { it.startedAt }
    }

    // ---------------------------------------------------------------- paid plan

    /** Pastor: ask the app owner to switch on group chat, prayer requests, pastor chat and calls. */
    suspend fun requestActivation(church: Church, contact: String, note: String) {
        db.merge("activation/${church.id}", mapOf(
            "churchName" to church.name, "city" to church.city, "uid" to uid, "name" to myName,
            "email" to (auth.session?.email ?: ""), "contact" to contact.trim(), "note" to note.trim(), "requestedAt" to now(),
        ))
    }

    suspend fun activationRequest(churchId: String): ActivationRequest? = runCatching { db.get("activation/$churchId") }.getOrNull()?.let(::activation)

    /** True for the app owner (a document admins/{uid} exists). */
    suspend fun isAdmin(): Boolean = runCatching { db.get("admins/$uid") != null }.getOrDefault(false)

    // Admin only:
    suspend fun allChurches(): List<Church> = db.query("", "churches").map(::church).sortedBy { it.name.lowercase() }
    suspend fun activationRequests(): List<ActivationRequest> = db.query("", "activation").map(::activation).sortedByDescending { it.requestedAt }
    suspend fun setPremium(churchId: String, until: Instant?, plan: String) {
        db.merge("churches/$churchId", mapOf("premiumUntil" to until, "plan" to plan))
    }
    suspend fun closeActivationRequest(churchId: String) = db.delete("activation/$churchId")

    /** Free-trial length in days (set by the app owner). */
    suspend fun trialDays(): Int = runCatching { db.get("config/app")?.long("trialDays")?.toInt()?.takeIf { it > 0 } }.getOrNull() ?: 14
    suspend fun setTrialDays(days: Int) { db.merge("config/app", mapOf("trialDays" to days)) }

    /** Pastor: start the one free trial for this church. */
    suspend fun startTrial(churchId: String): Church {
        val days = trialDays()
        // A minute short of the limit so the server's clock check always passes.
        db.merge("churches/$churchId", mapOf("trialUntil" to now() + (days * 24 * 60 - 1).minutes))
        return church(db.get("churches/$churchId")!!)
    }

    // ---------------------------------------------------------------- alerts for notifications

    /** Things other people posted after [since] that this person should hear about. */
    suspend fun alerts(since: Instant): List<Alert> {
        val out = mutableListOf<Alert>()
        for (mc in myChurches()) {
            val cid = mc.church.id
            runCatching {
                db.query("churches/$cid", "announcements", listOf(Where.Gt("createdAt", since)), orderBy = "createdAt")
                    .map(::announcement).filter { it.uid != uid }
                    .forEach { out += Alert(cid, Alert.Kind.ANNOUNCEMENT, it.title, it.body, it.createdAt ?: since) }
            }
            val groups = runCatching { groups(cid).associateBy { it.id } }.getOrDefault(emptyMap())
            for (gid in mc.me.groups) runCatching {
                messages(groupChat(cid, gid), since).filter { it.uid != uid }.forEach {
                    out += Alert(cid, Alert.Kind.GROUP, groups[gid]?.name ?: mc.church.name, "${it.name}: ${it.text}", it.createdAt ?: since)
                }
            }
            runCatching {
                messages(threadPath(cid, uid), since).filter { it.uid != uid }.forEach {
                    out += Alert(cid, Alert.Kind.DIRECT, it.name, it.text, it.createdAt ?: since)
                }
            }
            runCatching {
                myRequests(cid).filter { (it.lastReplyAt ?: Instant.DISTANT_PAST) > since && it.lastReplyFrom != uid }.forEach {
                    out += Alert(cid, Alert.Kind.REPLY, mc.church.name, it.text, it.lastReplyAt ?: since)
                }
            }
            runCatching {
                meetings(cid, mc.me).filter { m ->
                    m.createdBy != uid && (m.createdAt ?: Instant.DISTANT_PAST) > since
                }.forEach { m ->
                    out += Alert(cid, Alert.Kind.MEETING, m.title, m.description.ifBlank { mc.church.name }, m.createdAt ?: since)
                }
            }
            if (mc.me.role.isLeader) {
                runCatching {
                    allRequests(cid, mc.me.role).filter { it.uid != uid }.forEach { r ->
                        if ((r.createdAt ?: Instant.DISTANT_PAST) > since)
                            out += Alert(cid, Alert.Kind.REQUEST, r.name, r.text, r.createdAt ?: since)
                        else if ((r.lastReplyAt ?: Instant.DISTANT_PAST) > since && r.lastReplyFrom == r.uid)
                            out += Alert(cid, Alert.Kind.REQUEST, r.name, r.text, r.lastReplyAt ?: since)
                    }
                }
                runCatching {
                    threads(cid).filter { (it.lastAt ?: Instant.DISTANT_PAST) > since && it.lastFrom != uid && it.lastFrom == it.memberUid }
                        .forEach { out += Alert(cid, Alert.Kind.DIRECT, it.memberName, it.lastText, it.lastAt ?: since) }
                }
            }
        }
        // App owner: new Church Plus requests.
        if (isAdmin()) runCatching {
            activationRequests().filter { (it.requestedAt ?: Instant.DISTANT_PAST) > since }.forEach {
                out += Alert(it.churchId, Alert.Kind.ACTIVATION, it.churchName, "${it.name} · ${it.contact}", it.requestedAt ?: since)
            }
        }
        return out.sortedBy { it.at }
    }

    // ---------------------------------------------------------------- mapping

    private fun church(d: Doc) = Church(d.id, d.str("name"), d.str("city"), d.str("code"), d.str("ownerUid"), d.time("premiumUntil"), d.time("trialUntil"),
        ChurchInfo(
            d.str("address"), d.str("mapUrl"), d.str("phone"), d.str("email"), d.str("website"), d.str("about"),
            runCatching { AppJson.decodeFromString(ListSerializer(ChurchService.serializer()), d.str("services").ifBlank { "[]" }) }.getOrDefault(emptyList()),
            runCatching { AppJson.decodeFromString(ListSerializer(SharedChannel.serializer()), d.str("channels").ifBlank { "[]" }) }.getOrDefault(emptyList()),
            d.str("verseTime"),
            runCatching { AppJson.decodeFromString(ListSerializer(DayVerse.serializer()), d.str("verses").ifBlank { "[]" }) }.getOrDefault(emptyList()),
            d.long("logoAt"), d.strings("backgrounds"), d.str("planId"), d.str("planStart"),
            d.long("pastorAt"),
            CardDesign(d.str("cardLogo").ifBlank { "top" }, d.str("cardPhoto").ifBlank { "right" }, d.str("cardLettering").ifBlank { "elegant" },
                d.str("cardFrame").ifBlank { "circle" }, d.str("cardInk").ifBlank { "gold" }, (d.fields["cardBold"] as? Boolean) ?: true),
        ))
    private fun activation(d: Doc) = ActivationRequest(
        d.id, d.str("churchName"), d.str("city"), d.str("uid"), d.str("name"), d.str("email"), d.str("contact"), d.str("note"), d.time("requestedAt"),
    )
    private fun member(d: Doc) = Member(d.id, d.str("name"), Role.of(d.str("role")), d.time("joinedAt"), d.strings("groups"), d.str("e2eKey"))
    private fun announcement(d: Doc) = Announcement(d.id, d.str("title"), d.str("body"), d.str("uid"), d.str("name"), d.time("createdAt"), d.bool("pinned"))
    private fun group(d: Doc) = Group(d.id, d.str("name"), d.str("description"), d.str("leaderUid"), d.str("leaderName"),
        d.ints("days"), d.str("time"), d.str("place"), d.time("createdAt"))
    @Suppress("UNCHECKED_CAST")
    private fun message(d: Doc): Message {
        val enc = d.fields["enc"] as? Map<String, Any?>
        val opened = enc?.let(::open)
        return Message(d.id, d.str("uid"), d.str("name"), if (enc == null) d.str("text") else opened ?: "", d.time("createdAt"),
            encrypted = enc != null, unreadable = enc != null && opened == null)
    }
    @Suppress("UNCHECKED_CAST")
    // ------------------------------------------------------------------ church pictures (logo, verse-card backgrounds)

    /** Saves a picture (base64 JPEG, under ~700 KB) for the church. Pastor only. */
    suspend fun saveMedia(churchId: String, id: String, kind: String, base64: String) {
        db.merge("churches/$churchId/media/$id", mapOf("kind" to kind, "data" to base64, "uid" to uid, "at" to now()))
    }

    suspend fun media(churchId: String, id: String): String? = db.get("churches/$churchId/media/$id")?.str("data")?.ifBlank { null }

    suspend fun deleteMedia(churchId: String, id: String) { runCatching { db.delete("churches/$churchId/media/$id") } }

    // ------------------------------------------------------------------ prayer chain

    /** Prayer requests every member can see and pray for. */
    suspend fun prayerWall(churchId: String): List<PrayerRequest> =
        db.query("churches/$churchId", "requests", listOf(Where.Eq("public", true))).map(::request).sortedByDescending { it.createdAt }

    /** "I prayed": once per person per request; updates the request's count. */
    suspend fun prayFor(churchId: String, requestId: String) {
        val base = "churches/$churchId/requests/$requestId"
        if (db.get("$base/prayed/$uid") == null) {
            posted("prayed", db.create("$base/prayed", mapOf("uid" to uid, "name" to myName, "at" to now()), id = uid))
        }
        val n = db.query(base, "prayed").size
        db.merge(base, mapOf("prayedCount" to n))
    }

    /** Names of people who prayed for a request, newest first. */
    suspend fun prayedBy(churchId: String, requestId: String): List<String> =
        db.query("churches/$churchId/requests/$requestId", "prayed").sortedByDescending { it.time("at") }.map { it.str("name") }

    // ------------------------------------------------------------------ verse reflections

    suspend fun reflections(churchId: String, date: String): List<Reflection> =
        db.query("churches/$churchId/days/$date", "reflections").map {
            Reflection(it.str("uid"), it.str("name"), it.str("text"), it.bool("amen"), it.time("at"))
        }.sortedByDescending { it.at }

    /** Says Amen and/or adds a short reflection on the day's verse (one per person per day; can be edited). */
    suspend fun reflect(churchId: String, date: String, text: String?, amen: Boolean) {
        val fields = mutableMapOf<String, Any?>("uid" to uid, "name" to myName, "amen" to amen, "at" to now())
        if (text != null) fields["text"] = text.trim().take(500)
        db.merge("churches/$churchId/days/$date/reflections/$uid", fields)
    }

    // ------------------------------------------------------------------ testimony wall

    private fun testimony(d: Doc) = Testimony(d.id, d.str("uid"), d.str("name"), d.str("text"), d.bool("approved"),
        d.time("createdAt"), d.time("approvedAt"), d.long("praises").toInt())

    suspend fun testimonies(churchId: String): List<Testimony> =
        db.query("churches/$churchId", "testimonies", listOf(Where.Eq("approved", true))).map(::testimony).sortedByDescending { it.approvedAt }

    /** Waiting for approval: all of them for leaders, your own for others. */
    suspend fun pendingTestimonies(churchId: String, leader: Boolean): List<Testimony> =
        (if (leader) db.query("churches/$churchId", "testimonies", listOf(Where.Eq("approved", false)))
        else db.query("churches/$churchId", "testimonies", listOf(Where.Eq("uid", uid))).filter { !it.bool("approved") })
            .map(::testimony).sortedByDescending { it.createdAt }

    suspend fun shareTestimony(churchId: String, text: String): Testimony = testimony(posted("testimonyNew", db.create("churches/$churchId/testimonies", mapOf(
        "uid" to uid, "name" to myName, "text" to text.trim(), "approved" to false, "praises" to 0, "createdAt" to now(),
    ))))

    suspend fun approveTestimony(churchId: String, id: String) {
        posted("testimony", db.merge("churches/$churchId/testimonies/$id", mapOf("approved" to true, "approvedBy" to uid, "approvedAt" to now())))
    }

    suspend fun deleteTestimony(churchId: String, id: String) = db.delete("churches/$churchId/testimonies/$id")

    /** "Praise God 🙌" on a testimony (once per person). */
    suspend fun praise(churchId: String, id: String) {
        val base = "churches/$churchId/testimonies/$id"
        if (db.get("$base/praise/$uid") == null) db.create("$base/praise", mapOf("uid" to uid, "at" to now()), id = uid)
        db.merge(base, mapOf("praises" to db.query(base, "praise").size))
    }

    // ------------------------------------------------------------------ church reading plan

    suspend fun planProgress(churchId: String): List<PlanProgress> = db.query("churches/$churchId", "plan").map {
        PlanProgress(it.str("uid"), it.str("name"), it.str("planId"), it.str("start"),
            ((it.fields["done"] as? List<*>)?.mapNotNull { x -> (x as? Long)?.toInt() } ?: emptyList()).toSet(), it.time("at"))
    }

    /** Marks a plan day read (or not). Progress is kept per plan and start date. */
    suspend fun markPlanDay(churchId: String, planId: String, start: String, day: Int, read: Boolean, current: Set<Int>) {
        val done = (if (read) current + day else current - day).sorted()
        db.merge("churches/$churchId/plan/$uid", mapOf("uid" to uid, "name" to myName, "planId" to planId, "start" to start, "done" to done, "at" to now()))
    }

    private fun request(d: Doc): PrayerRequest {
        val enc = d.fields["enc"] as? Map<String, Any?>
        val opened = enc?.let(::open)
        return PrayerRequest(d.id, d.str("uid"), d.str("name"), if (enc == null) d.str("text") else opened ?: "", d.bool("pastorOnly"),
            RequestStatus.of(d.str("status")), d.time("createdAt"), d.time("lastReplyAt"), d.str("lastReplyFrom"),
            encrypted = enc != null, unreadable = enc != null && opened == null,
            public = d.bool("public"), prayedCount = d.long("prayedCount").toInt())
    }
    private fun meeting(d: Doc) = Meeting(
        d.id, d.str("title"), d.str("description"), d.time("startsAt"), d.long("durationMin").toInt().takeIf { it > 0 } ?: 60,
        d.str("link"), d.bool("inApp"), d.bool("video"), d.str("groupId"), d.str("channel"), d.str("createdBy"), d.str("createdByName"), d.time("createdAt"),
    )
    @Suppress("UNCHECKED_CAST")
    private fun call(d: Doc) = Call(
        d.id, d.str("title"), d.str("channel"), d.bool("video"), d.str("groupId"), d.str("threadUid"),
        d.str("startedBy"), d.str("startedByName"), d.time("startedAt"), d.time("aliveAt"), d.bool("active"),
        ((d.fields["names"] as? Map<String, Any?>) ?: emptyMap()).mapNotNull { (k, v) ->
            k.removePrefix("u").toIntOrNull()?.let { it to (v as? String ?: "") }
        }.toMap(),
    )
    private fun thread(d: Doc) = Thread(d.id, d.str("memberName"), d.str("lastText"), d.time("lastAt"), d.str("lastFrom"))

    companion object {
        private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun newCode() = (1..6).map { CODE_CHARS[Random.nextInt(CODE_CHARS.length)] }.joinToString("")
        /** Hard-to-guess call room name. */
        fun newChannel() = "bw_" + (1..24).map { "abcdefghijkmnpqrstuvwxyz23456789"[Random.nextInt(32)] }.joinToString("")
    }
}
