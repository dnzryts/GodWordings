package com.biblewordings.app.community

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlin.random.Random

enum class Role(val code: String) {
    PASTOR("pastor"), LEADER("leader"), MEMBER("member");
    val isLeader get() = this != MEMBER
    companion object { fun of(c: String) = entries.firstOrNull { it.code == c } ?: MEMBER }
}

data class Church(val id: String, val name: String, val city: String, val code: String, val ownerUid: String)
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

data class Alert(val churchId: String, val kind: Kind, val title: String, val text: String, val at: Instant) {
    enum class Kind { ANNOUNCEMENT, GROUP, REQUEST, REPLY, DIRECT }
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
        return out.sortedBy { it.at }
    }

    // ---------------------------------------------------------------- mapping

    private fun church(d: Doc) = Church(d.id, d.str("name"), d.str("city"), d.str("code"), d.str("ownerUid"))
    private fun member(d: Doc) = Member(d.id, d.str("name"), Role.of(d.str("role")), d.time("joinedAt"), d.strings("groups"))
    private fun announcement(d: Doc) = Announcement(d.id, d.str("title"), d.str("body"), d.str("uid"), d.str("name"), d.time("createdAt"), d.bool("pinned"))
    private fun group(d: Doc) = Group(d.id, d.str("name"), d.str("description"), d.str("leaderUid"), d.str("leaderName"),
        d.ints("days"), d.str("time"), d.str("place"), d.time("createdAt"))
    private fun message(d: Doc) = Message(d.id, d.str("uid"), d.str("name"), d.str("text"), d.time("createdAt"))
    private fun request(d: Doc) = PrayerRequest(d.id, d.str("uid"), d.str("name"), d.str("text"), d.bool("pastorOnly"),
        RequestStatus.of(d.str("status")), d.time("createdAt"), d.time("lastReplyAt"), d.str("lastReplyFrom"))
    private fun thread(d: Doc) = Thread(d.id, d.str("memberName"), d.str("lastText"), d.time("lastAt"), d.str("lastFrom"))

    companion object {
        private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun newCode() = (1..6).map { CODE_CHARS[Random.nextInt(CODE_CHARS.length)] }.joinToString("")
    }
}
