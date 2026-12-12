package com.biblewordings.app.community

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
) {
    val isPaid: Boolean get() = (premiumUntil ?: Instant.DISTANT_PAST) > Clock.System.now()
    val inTrial: Boolean get() = !isPaid && (trialUntil ?: Instant.DISTANT_PAST) > Clock.System.now()
    /** Paid features available (paid plan or trial). */
    val isPremium: Boolean get() = isPaid || inTrial
    val trialUsed: Boolean get() = trialUntil != null
    /** Whole days left in the trial (0 on the last day). */
    val trialDaysLeft: Int get() = trialUntil?.let { ((it - Clock.System.now()).inWholeHours / 24).toInt().coerceAtLeast(0) } ?: 0
}

/** A pastor's request to switch on the paid features. */
data class ActivationRequest(
    val churchId: String, val churchName: String, val city: String,
    val uid: String, val name: String, val email: String, val contact: String, val note: String,
    val requestedAt: Instant?,
)
data class Member(val uid: String, val name: String, val role: Role, val joinedAt: Instant?, val groups: List<String>)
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

data class Message(val id: String, val uid: String, val name: String, val text: String, val createdAt: Instant?)

enum class RequestStatus(val code: String) {
    OPEN("open"), PRAYING("praying"), ANSWERED("answered");
    companion object { fun of(c: String) = entries.firstOrNull { it.code == c } ?: OPEN }
}

data class PrayerRequest(
    val id: String, val uid: String, val name: String, val text: String,
    val pastorOnly: Boolean, val status: RequestStatus,
    val createdAt: Instant?, val lastReplyAt: Instant?, val lastReplyFrom: String,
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
class Community(val auth: FireAuth, private val db: FireStore) {
    val uid: String get() = auth.session?.uid ?: ""
    val signedIn: Boolean get() = auth.session != null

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
            // A church you were removed from answers "permission denied": just leave it out.
            val c = runCatching { db.get("churches/$id") }.getOrNull()?.let(::church) ?: return@mapNotNull null
            val m = runCatching { db.get("churches/$id/members/$uid") }.getOrNull()?.let(::member) ?: return@mapNotNull null
            MyChurch(c, m)
        }
    }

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

    suspend fun members(churchId: String): List<Member> =
        db.query("churches/$churchId", "members").map(::member)
            .sortedWith(compareBy({ it.role.ordinal }, { it.name.lowercase() }))

    suspend fun setRole(churchId: String, memberUid: String, role: Role) {
        db.merge("churches/$churchId/members/$memberUid", mapOf("role" to role.code))
    }

    suspend fun removeMember(churchId: String, memberUid: String) = db.delete("churches/$churchId/members/$memberUid")

    private fun memberFields(role: Role) = mapOf("name" to myName, "role" to role.code, "joinedAt" to now(), "groups" to emptyList<String>())

    // ---------------------------------------------------------------- announcements

    suspend fun announcements(churchId: String): List<Announcement> =
        db.query("churches/$churchId", "announcements", orderBy = "createdAt", descending = true, limit = 60)
            .map(::announcement).sortedByDescending { it.pinned }

    suspend fun postAnnouncement(churchId: String, title: String, body: String, pinned: Boolean): Announcement =
        announcement(db.create("churches/$churchId/announcements", mapOf(
            "title" to title.trim(), "body" to body.trim(), "uid" to uid, "name" to myName,
            "createdAt" to now(), "pinned" to pinned,
        )))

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

    suspend fun send(parent: String, text: String, collection: String = "messages"): Message =
        message(db.create("$parent/$collection", mapOf("uid" to uid, "name" to myName, "text" to text.trim(), "createdAt" to now())))

    suspend fun deleteMessage(path: String) = db.delete(path)

    // ---------------------------------------------------------------- prayer requests to the pastor

    suspend fun postRequest(churchId: String, text: String, pastorOnly: Boolean): PrayerRequest =
        request(db.create("churches/$churchId/requests", mapOf(
            "uid" to uid, "name" to myName, "text" to text.trim(), "pastorOnly" to pastorOnly,
            "status" to RequestStatus.OPEN.code, "createdAt" to now(),
        )))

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
        val f = mutableMapOf<String, Any?>("lastText" to text.trim().take(120), "lastAt" to m.createdAt, "lastFrom" to uid)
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
        return if (id == null) meeting(db.create("churches/$churchId/meetings", fields + mapOf(
            "channel" to newChannel(), "createdBy" to uid, "createdByName" to myName, "createdAt" to now(),
        ))) else meeting(db.merge("churches/$churchId/meetings/$id", fields))
    }

    suspend fun deleteMeeting(churchId: String, id: String) = db.delete("churches/$churchId/meetings/$id")

    // ---------------------------------------------------------------- live calls

    private fun callPath(churchId: String, id: String) = "churches/$churchId/calls/$id"

    /** Starts a call: church-wide (leaders), for a group, or privately with the pastor ([threadUid]). */
    suspend fun startCall(churchId: String, title: String, video: Boolean, groupId: String = "", threadUid: String = ""): Call =
        call(db.create("churches/$churchId/calls", callFields(title, newChannel(), video, groupId, threadUid) + mapOf(
            "startedBy" to uid, "startedByName" to myName, "startedAt" to now(),
        )))

    /** Opens (or re-opens) the call that belongs to an in-app meeting. */
    suspend fun meetingCall(churchId: String, m: Meeting): Call {
        val path = callPath(churchId, m.id)
        val existing = runCatching { db.get(path) }.getOrNull()
        val fields = callFields(m.title, m.channel.ifBlank { newChannel() }, m.video, m.groupId, "")
        return if (existing == null) call(db.create("churches/$churchId/calls", fields + mapOf(
            "startedBy" to uid, "startedByName" to myName, "startedAt" to now(),
        ), id = m.id))
        else call(db.merge(path, mapOf("active" to true, "aliveAt" to now())))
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
                    out += Alert(cid, Alert.Kind.MEETING, m.title, m.description.ifBlank { mc.church.name }, since)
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

    private fun church(d: Doc) = Church(d.id, d.str("name"), d.str("city"), d.str("code"), d.str("ownerUid"), d.time("premiumUntil"), d.time("trialUntil"))
    private fun activation(d: Doc) = ActivationRequest(
        d.id, d.str("churchName"), d.str("city"), d.str("uid"), d.str("name"), d.str("email"), d.str("contact"), d.str("note"), d.time("requestedAt"),
    )
    private fun member(d: Doc) = Member(d.id, d.str("name"), Role.of(d.str("role")), d.time("joinedAt"), d.strings("groups"))
    private fun announcement(d: Doc) = Announcement(d.id, d.str("title"), d.str("body"), d.str("uid"), d.str("name"), d.time("createdAt"), d.bool("pinned"))
    private fun group(d: Doc) = Group(d.id, d.str("name"), d.str("description"), d.str("leaderUid"), d.str("leaderName"),
        d.ints("days"), d.str("time"), d.str("place"), d.time("createdAt"))
    private fun message(d: Doc) = Message(d.id, d.str("uid"), d.str("name"), d.str("text"), d.time("createdAt"))
    private fun request(d: Doc) = PrayerRequest(d.id, d.str("uid"), d.str("name"), d.str("text"), d.bool("pastorOnly"),
        RequestStatus.of(d.str("status")), d.time("createdAt"), d.time("lastReplyAt"), d.str("lastReplyFrom"))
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
