package com.biblewordings.app.community

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Clock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Runs against the Firebase emulators (auth :9099, firestore :8080) with firestore.rules loaded.
 * CI: firebase emulators:exec --only auth,firestore "./gradlew :shared:jvmTest"
 */
class CommunityTest {
    private val cfg = FirebaseConfig(
        apiKey = "fake-api-key", projectId = "demo-godwordings",
        authHost = "http://127.0.0.1:9099", firestoreHost = "http://127.0.0.1:8080",
    )
    private val http = HttpClient()
    private val run = Clock.System.now().toEpochMilliseconds()

    private fun client(): Community { val a = FireAuth(cfg, http); return Community(a, FireStore(cfg, http, a), MemoryKeyStore()) }

    private suspend fun user(name: String): Community = client().also {
        it.auth.signUp("$name.$run@example.com", "secret123", name.replaceFirstChar { c -> c.uppercase() })
        it.saveProfile(name.replaceFirstChar { c -> c.uppercase() })
    }

    /** Emulator only: write admins/{uid} bypassing rules (like adding it in the Firebase console). */
    private suspend fun makeAdmin(uid: String) {
        http.patch("${cfg.firestoreHost}/v1/projects/${cfg.projectId}/databases/(default)/documents/admins/$uid") {
            header("Authorization", "Bearer owner")
            contentType(ContentType.Application.Json)
            setBody("""{"fields":{"name":{"stringValue":"Test admin"}}}""")
        }
    }

    private suspend fun denied(block: suspend () -> Unit) {
        val e = assertFailsWith<FirebaseException> { block() }
        assertTrue(e.permissionDenied, "expected permission denied, got ${e.status} ${e.message}")
    }

    @Test
    fun churchCommunity() = runBlocking {
        val pastor = user("pastor")
        val member = user("mary")
        val leader = user("luke")
        val outsider = user("otto")

        // Sign in again with the password, and refresh an expired token.
        val again = client()
        again.auth.signIn("mary.$run@example.com", "secret123")
        assertEquals(member.uid, again.uid)
        assertFailsWith<FirebaseException> { client().auth.signIn("mary.$run@example.com", "wrong-password") }

        // Pastor creates a church; others find it by code and join.
        val mc = pastor.createChurch("Grace Church", "Singapore")
        val cid = mc.church.id
        assertEquals(Role.PASTOR, mc.me.role)
        assertEquals(6, mc.church.code.length)
        val found = assertNotNull(member.findChurch(mc.church.code.lowercase()))
        assertEquals(Role.MEMBER, member.join(found).me.role)
        leader.join(found)
        assertEquals(listOf(cid), member.myChurches().map { it.church.id })

        // Paid features are off until the app owner activates the church.
        denied { member.postRequest(cid, "Before activation", pastorOnly = true) }
        denied { pastor.startCall(cid, "Before activation", video = false) }
        denied { member.requestActivation(mc.church, "", "") }
        pastor.requestActivation(mc.church, "+65 8123 4567", "Please activate for our church")
        denied { pastor.setPremium(cid, Clock.System.now() + kotlin.time.Duration.parse("365d"), "yearly") }
        pastor.updateChurch(cid, "Grace Church", "Singapore")

        // Church settings: the pastor saves them once; every member reads them with the church.
        val settings = ChurchInfo(
            address = "1 Grace Road", phone = "+65 6123 4567", website = "grace.example.org", about = "Welcome!",
            services = listOf(com.biblewordings.app.data.ChurchService(id = 11, title = "Sunday worship", days = setOf(7), time = "09:30")),
            channels = listOf(SharedChannel("c:UCabcdefghijklmnopqrstuv", "Grace Sermons", "https://youtube.com/@grace")),
        )
        pastor.updateChurchSettings(cid, "Grace Church", "Singapore", settings)
        val seen = member.myChurches().first { it.church.id == cid }.church
        assertEquals("1 Grace Road", seen.info.address)
        assertEquals("Welcome!", seen.info.about)
        assertEquals(listOf("Sunday worship"), seen.info.services.map { it.title })
        assertEquals("09:30", seen.info.services.first().time)
        assertEquals(listOf("c:UCabcdefghijklmnopqrstuv"), seen.info.channels.map { it.key })
        // Verse of the day from the pastor travels with the church settings.
        pastor.updateChurchSettings(cid, "Grace Church", "Singapore", settings.copy(verseTime = "06:30",
            verses = listOf(DayVerse("2026-12-25", "Luke 2:11", "For unto you is born this day…"))))
        val withVerse = member.myChurches().first { it.church.id == cid }.church.info
        assertEquals("06:30", withVerse.verseTime)
        assertEquals(listOf("Luke 2:11"), withVerse.verses.map { it.ref })
        denied { member.updateChurchSettings(cid, "Hijacked", "", ChurchInfo()) }
        denied { leader.updateChurchSettings(cid, "Hijacked", "", ChurchInfo()) }
        assertTrue(ChurchSync.localId(cid, 11) < 0)
        assertEquals(ChurchSync.localId(cid, 11), ChurchSync.localId(cid, 11))
        val admin = user("admin")
        makeAdmin(admin.uid)
        assertTrue(admin.isAdmin())
        assertTrue(!pastor.isAdmin())
        assertEquals(cid, admin.activationRequests().first { it.churchId == cid }.churchId)
        assertTrue(admin.allChurches().any { it.id == cid })
        admin.setPremium(cid, Clock.System.now() + kotlin.time.Duration.parse("30d"), "monthly")
        admin.closeActivationRequest(cid)
        assertTrue(pastor.myChurches().single().church.isPremium)

        // Free trial: once per church, no longer than the owner allows.
        admin.setTrialDays(7)
        val other = leader.createChurch("Hope Chapel", "Johor").church
        assertTrue(!other.isPremium)
        val trial = leader.startTrial(other.id)
        assertTrue(trial.isPremium && trial.inTrial && trial.trialDaysLeft in 5..7, "$trial")
        denied { leader.startTrial(other.id) }
        denied {
            FireStore(cfg, http, leader.auth).merge("churches/${other.id}", mapOf("trialUntil" to Clock.System.now() + kotlin.time.Duration.parse("30d")))
        }
        assertEquals(7, member.trialDays())
        leader.requestActivation(other, "+60 12 345 6789", "Trial is great")
        assertTrue(admin.alerts(kotlinx.datetime.Instant.DISTANT_PAST).any { it.kind == Alert.Kind.ACTIVATION && it.churchId == other.id })
        leader.leave(other.id)

        // Nobody can make themselves pastor or join as one.
        denied { outsider.auth.let { FireStore(cfg, http, it) }.create("churches/$cid/members", mapOf("name" to "x", "role" to "pastor"), id = outsider.uid) }
        denied { member.setRole(cid, member.uid, Role.PASTOR) }
        pastor.setRole(cid, leader.uid, Role.LEADER)
        assertEquals(Role.LEADER, leader.myChurches().single().me.role)
        assertEquals(3, pastor.members(cid).size)

        // Announcements: leaders post, members read, outsiders see nothing.
        denied { member.postAnnouncement(cid, "Hi", "Not allowed", false) }
        val since = Clock.System.now() - 1.seconds
        // Push: the app reports what it saved (kind + path) so the push service can notify people.
        val posted = mutableListOf<Pair<String, String>>()
        pastor.onPosted = { kind, path -> posted += kind to path }
        val xmas = pastor.postAnnouncement(cid, "Christmas service", "Dec 25, 9 AM", pinned = true)
        assertEquals(listOf("announcement" to "churches/$cid/announcements/${xmas.id}"), posted)
        pastor.onPosted = null
        // Each phone's push address is kept on the member's own record (up to 5 phones, newest last).
        member.savePushToken(cid, "token-a"); member.savePushToken(cid, "token-b"); member.savePushToken(cid, "token-a")
        denied { leader.savePushToken(cid + "-other", "x") }
        leader.postAnnouncement(cid, "Youth camp", "Register by Friday", pinned = false)
        val news = member.announcements(cid)
        assertEquals("Christmas service", news.first().title)
        assertEquals(2, news.size)
        denied { outsider.announcements(cid) }

        // Cell group with a weekly schedule and chat.
        val g = leader.saveGroup(cid, null, "North cell", "Prayer & Bible study", listOf(3), "19:30", "Block 12, #04-56")
        assertEquals(listOf(3), member.groups(cid).single().days)
        denied { member.send(member.groupChat(cid, g.id), "Hello before joining") }
        member.joinGroup(cid, g.id)
        member.send(member.groupChat(cid, g.id), "See you Wednesday!")
        assertEquals(listOf("See you Wednesday!"), leader.messages(leader.groupChat(cid, g.id)).map { it.text })
        denied { outsider.messages(outsider.groupChat(cid, g.id)) }
        assertEquals(2, member.groupMembers(cid, g.id).size)
        assertTrue(g.id in member.myChurches().single().me.groups)

        // Prayer requests: a pastor-only one is hidden from leaders.
        val secret = member.postRequest(cid, "Please pray for my mother's surgery", pastorOnly = true)
        val shared = member.postRequest(cid, "Pray for my exams", pastorOnly = false)
        assertEquals(2, pastor.allRequests(cid, Role.PASTOR).size)
        assertEquals(listOf(shared.id), leader.allRequests(cid, Role.LEADER).map { it.id })
        denied { leader.allRequests(cid, Role.PASTOR) }
        denied { outsider.myRequests(cid) }
        pastor.reply(cid, secret.id, "Praying with you. I'll visit on Sunday.")
        pastor.setStatus(cid, secret.id, RequestStatus.PRAYING)
        val mine = member.myRequests(cid)
        assertEquals(RequestStatus.PRAYING, mine.first { it.id == secret.id }.status)
        assertEquals("Praying with you. I'll visit on Sunday.", member.messages(member.requestPath(cid, secret.id), collection = "replies").single().text)
        denied { leader.messages(leader.requestPath(cid, secret.id), collection = "replies") }

        // Private chat with the pastor.
        member.sendDirect(cid, member.uid, "Pastor, can we talk this week?")
        val t = pastor.threads(cid).single()
        assertEquals("Mary", t.memberName)
        pastor.sendDirect(cid, t.memberUid, "Yes — Thursday 4 PM?")
        assertEquals(2, member.messages(member.threadPath(cid, member.uid)).size)
        denied { outsider.messages(outsider.threadPath(cid, member.uid)) }
        assertEquals(2, leader.messages(leader.threadPath(cid, member.uid)).size) // leaders help the pastor

        // Prayer meetings: church-wide and for the cell only.
        val start = Clock.System.now() + kotlin.time.Duration.parse("2h")
        denied { member.saveMeeting(cid, null, "My meeting", "", start, 60, "", true, false, "") }
        val churchMeeting = pastor.saveMeeting(cid, null, "Friday prayer", "Join online", start, 60, "https://meet.google.com/abc-defg-hij", false, true, "")
        val cellMeeting = leader.saveMeeting(cid, null, "North cell prayer", "", start, 45, "", true, false, g.id)
        assertEquals(setOf(churchMeeting.id, cellMeeting.id), member.upcomingMeetings(cid, member.myChurches().single().me).map { it.id }.toSet())
        val outsiderAsMember = Member(outsider.uid, "Otto", Role.MEMBER, null, emptyList())
        assertTrue(outsider.upcomingMeetings(cid, outsiderAsMember).isEmpty())

        // Live calls: the in-app cell meeting, a group call, and a private call with the pastor.
        val meetingCall = member.meetingCall(cid, cellMeeting)
        assertEquals(cellMeeting.channel, meetingCall.channel)
        member.inCall(cid, meetingCall.id, 4242)
        assertEquals("Mary", leader.getCall(cid, meetingCall.id)!!.names[4242])
        denied { outsider.startCall(cid, "Hijack", video = true) }
        denied { member.startCall(cid, "Church-wide", video = false) }
        val privateCall = member.startCall(cid, "Mary", video = true, threadUid = member.uid)
        val pastorSees = pastor.liveCalls(cid, pastor.myChurches().single().me).map { it.id }
        assertTrue(privateCall.id in pastorSees && meetingCall.id in pastorSees, "$pastorSees")
        val memberMe = member.myChurches().single().me
        assertEquals(setOf(meetingCall.id, privateCall.id), member.liveCalls(cid, memberMe).map { it.id }.toSet())
        member.endCall(cid, privateCall.id)
        assertEquals(listOf(meetingCall.id), member.liveCalls(cid, memberMe).map { it.id })

        // Alerts for notifications.
        val memberAlerts = member.alerts(since).map { it.kind }
        assertTrue(Alert.Kind.ANNOUNCEMENT in memberAlerts, "$memberAlerts")
        assertTrue(Alert.Kind.REPLY in memberAlerts, "$memberAlerts")
        assertTrue(Alert.Kind.DIRECT in memberAlerts, "$memberAlerts")
        assertTrue(Alert.Kind.MEETING in memberAlerts, "$memberAlerts")
        member.sendDirect(cid, member.uid, "Thursday works, thank you!")
        val pastorAlerts = pastor.alerts(since).map { it.kind }
        assertTrue(Alert.Kind.REQUEST in pastorAlerts, "$pastorAlerts")
        assertTrue(Alert.Kind.DIRECT in pastorAlerts, "$pastorAlerts")

        // End-to-end encryption.
        val (pubA, privA) = E2ECrypto.newKeyPair(); val (pubB, privB) = E2ECrypto.newKeyPair()
        val box = E2ECrypto.encrypt("Hello 👋 வணக்கம் 你好", mapOf("a" to pubA, "b" to pubB))
        assertEquals("Hello 👋 வணக்கம் 你好", E2ECrypto.decrypt(box, "b", privB))
        assertEquals(null, E2ECrypto.decrypt(box, "b", privA))
        assertEquals(null, E2ECrypto.decrypt(box, "c", privA))

        member.setE2E(true); pastor.setE2E(true)
        member.forgetCachedMembers(); pastor.forgetCachedMembers()
        val thread = member.threadPath(cid, member.uid)
        assertTrue(member.e2eStatus(thread).encrypted, "${member.e2eStatus(thread)}")
        member.sendDirect(cid, member.uid, "Secret: please pray for my family")
        val raw = FireStore(cfg, http, pastor.auth).query(thread, "messages", orderBy = "createdAt", descending = true, limit = 1).single()
        assertEquals("", raw.str("text"))
        assertTrue(raw.fields["enc"] != null && "Secret" !in raw.fields.toString())
        val pastorView = pastor.messages(thread).last()
        assertTrue(pastorView.encrypted && pastorView.text == "Secret: please pray for my family", "$pastorView")
        assertTrue(leader.messages(thread).last().unreadable)
        val groupStatus = member.e2eStatus(member.groupChat(cid, g.id))
        assertTrue(!groupStatus.encrypted && "Luke" in groupStatus.missing, "$groupStatus")
        assertTrue(!member.send(member.groupChat(cid, g.id), "Hello all").encrypted)
        val secretRequest = member.postRequest(cid, "Private request", pastorOnly = true)
        assertTrue(secretRequest.encrypted && secretRequest.text == "Private request")
        assertEquals("Private request", pastor.allRequests(cid, Role.PASTOR).first { it.id == secretRequest.id }.text)
        pastor.reply(cid, secretRequest.id, "Praying for you")
        val reply = member.messages(member.requestPath(cid, secretRequest.id), collection = "replies").last()
        assertTrue(reply.encrypted && reply.text == "Praying for you", "$reply")
        pastor.setE2E(false)
        member.forgetCachedMembers()
        assertTrue(!member.e2eStatus(thread).encrypted)
        assertEquals("Secret: please pray for my family", pastor.messages(thread).first { it.encrypted }.text) // old ones stay readable

        // Token refresh keeps working.
        member.auth.expireNow()
        assertEquals(2, member.announcements(cid).size)

        // Leaving removes access.
        member.leave(cid)
        assertTrue(member.myChurches().isEmpty())
        denied { member.announcements(cid) }
    }

    @Test
    fun prayingAndReadingTogether() = runBlocking {
        val pastor = user("pam")
        val anna = user("anna")
        val ben = user("ben")
        val outsider = user("olga")
        val cid = pastor.createChurch("Together Church", "Chennai").church.id
        val code = pastor.myChurches().single().church.code
        anna.join(assertNotNull(anna.findChurch(code)))
        ben.join(assertNotNull(ben.findChurch(code)))
        val admin = user("adm")
        makeAdmin(admin.uid)
        admin.setPremium(cid, Clock.System.now() + kotlin.time.Duration.parse("30d"), "monthly")

        // Prayer chain: a public request is on everyone's prayer wall; each "I prayed" counts once.
        val req = anna.postRequest(cid, "Please pray for my exams", pastorOnly = false, public = true)
        assertEquals(listOf("Please pray for my exams"), ben.prayerWall(cid).map { it.text })
        ben.prayFor(cid, req.id); ben.prayFor(cid, req.id); pastor.prayFor(cid, req.id)
        assertEquals(2, anna.prayerWall(cid).single().prayedCount)
        assertEquals(setOf("Ben", "Pam"), anna.prayedBy(cid, req.id).toSet())
        denied { outsider.prayerWall(cid) }
        // A private request stays off the wall, and others can't change someone's request text.
        anna.postRequest(cid, "Private matter", pastorOnly = true)
        assertEquals(1, ben.prayerWall(cid).size)

        // Verse reflections: Amen + a short note, one per person per day.
        anna.reflect(cid, "2026-12-20", "Such comfort today", amen = true)
        ben.reflect(cid, "2026-12-20", null, amen = true)
        ben.reflect(cid, "2026-12-20", "Amen!", amen = true)
        val refl = pastor.reflections(cid, "2026-12-20")
        assertEquals(2, refl.size)
        assertTrue(refl.all { it.amen })
        denied { outsider.reflect(cid, "2026-12-20", "hi", amen = true) }

        // Testimonies: hidden until a pastor approves; then everyone can praise once.
        val t = ben.shareTestimony(cid, "God healed my father!")
        assertTrue(anna.testimonies(cid).isEmpty())
        assertEquals(listOf(t.id), ben.pendingTestimonies(cid, leader = false).map { it.id })
        assertEquals(listOf(t.id), pastor.pendingTestimonies(cid, leader = true).map { it.id })
        denied { anna.approveTestimony(cid, t.id) }
        pastor.approveTestimony(cid, t.id)
        anna.praise(cid, t.id); anna.praise(cid, t.id)
        assertEquals(1, ben.testimonies(cid).single().praises)

        // Reading plan: everyone's progress is visible to the church.
        anna.markPlanDay(cid, "gospels30", "2026-12-20", 0, true, emptySet())
        anna.markPlanDay(cid, "gospels30", "2026-12-20", 1, true, setOf(0))
        assertEquals(setOf(0, 1), pastor.planProgress(cid).single { it.uid == anna.uid }.done)
        val plan = ReadingPlans.byId("gospels30")!!
        val days = ReadingPlans.days(plan) { b -> mapOf(40 to 28, 41 to 16, 42 to 24, 43 to 21)[b] ?: 0 }
        assertEquals(30, days.size)
        assertEquals(89, days.sumOf { it.chapters.size })
        assertEquals(2, ReadingPlans.streak(setOf(0, 1), 1))
        assertEquals(2, ReadingPlans.streak(setOf(0, 1), 2))   // today not read yet: still counts to yesterday

        // Church pictures: only the pastor uploads; members can read.
        pastor.saveMedia(cid, "logo", "logo", "aGVsbG8=")
        assertEquals("aGVsbG8=", anna.media(cid, "logo"))
        denied { anna.saveMedia(cid, "logo", "logo", "eA==") }
        denied { outsider.media(cid, "logo") }
    }
}
