package com.biblewordings.app.data

import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Time
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.serialization.Serializable

data class PlanState(val planId: String, val start: String, val done: Set<Int>) {
    /** 1-based day the plan is on today (by calendar), capped at the plan length. */
    fun today(length: Int): Int {
        val start = runCatching { LocalDate.parse(start) }.getOrNull() ?: return 1
        return (start.daysUntil(Time.today()) + 1).coerceIn(1, length)
    }
}

/** The four steps of a day with God, shown as "Today's journey". */
enum class Step { READ, REFLECT, PRAY, SHARE }

data class Progress(
    val plans: Map<String, PlanState> = emptyMap(),
    val activeDays: Set<String> = emptySet(),   // yyyy-MM-dd on which the user read or prayed
    /** Days (yyyy-MM-dd) each step was done. */
    val steps: Map<Step, Set<String>> = emptyMap(),
    /** Every chapter ever read, as "book:chapter". */
    val chapters: Set<String> = emptySet(),
    /** Verses shared (all time). */
    val shares: Int = 0,
) {
    fun doneToday(step: Step): Boolean = Time.today().toString() in steps[step].orEmpty()
    val todaySteps: Set<Step> get() = Step.entries.filter { doneToday(it) }.toSet()
    fun days(step: Step): Set<String> = steps[step].orEmpty()

    /** Days in a row with activity, ending today (or yesterday if nothing yet today). */
    val streak: Int get() {
        var d = Time.today()
        if (d.toString() !in activeDays) d = Time.plusDays(d, -1)
        var n = 0
        while (d.toString() in activeDays) { n++; d = Time.plusDays(d, -1) }
        return n
    }
}

@Serializable private data class PlanDto(val id: String, val start: String, val done: List<Int> = emptyList())
@Serializable private data class ProgressDto(
    val plans: List<PlanDto> = emptyList(), val days: List<String> = emptyList(),
    val read: List<String> = emptyList(), val reflect: List<String> = emptyList(),
    val pray: List<String> = emptyList(), val share: List<String> = emptyList(),
    val chapters: List<String> = emptyList(), val shares: Int = 0,
)

/** Reading-plan progress and the reading/prayer streak, stored as progress.json. */
object ProgressRepository {
    const val FILE = "progress.json"
    private val _state = MutableStateFlow(Progress())
    private var loaded = false
    val state: StateFlow<Progress> get() { ensure(); return _state }

    private fun ensure() { if (!loaded) { loaded = true; _state.value = read() } }

    suspend fun startPlan(id: String) { ensure(); save(_state.value.let { it.copy(plans = it.plans + (id to PlanState(id, Time.today().toString(), emptySet()))) }) }

    suspend fun stopPlan(id: String) { ensure(); save(_state.value.let { it.copy(plans = it.plans - id) }) }

    suspend fun setDayDone(id: String, day: Int, done: Boolean) {
        ensure()
        val p = _state.value.plans[id] ?: return
        val next = p.copy(done = if (done) p.done + day else p.done - day)
        save(_state.value.copy(plans = _state.value.plans + (id to next)))
        if (done) markActive()
    }

    suspend fun markActive() {
        ensure()
        val today = Time.today().toString()
        if (today in _state.value.activeDays) return
        val cutoff = Time.plusDays(Time.today(), -400).toString()
        save(_state.value.copy(activeDays = (_state.value.activeDays + today).filter { it >= cutoff }.toSet()))
    }

    /**
     * Marks a step of today's journey done. Returns true when this completed something new
     * (so the app can celebrate); reading/praying also count towards the streak.
     */
    suspend fun mark(step: Step): Boolean {
        ensure()
        val today = Time.today().toString()
        val p = _state.value
        val before = p.steps[step].orEmpty()
        val shares = if (step == Step.SHARE) p.shares + 1 else p.shares
        if (today in before) { if (shares != p.shares) save(p.copy(shares = shares)); return false }
        val cutoff = Time.plusDays(Time.today(), -800).toString()
        save(p.copy(steps = p.steps + (step to (before + today).filter { it >= cutoff }.toSet()), shares = shares))
        markActive()
        return true
    }

    /** A chapter read (counts for the Bible progress ring and badges). */
    suspend fun markChapter(book: Int, chapter: Int) {
        ensure()
        val key = "$book:$chapter"
        if (key in _state.value.chapters) return
        save(_state.value.copy(chapters = _state.value.chapters + key))
    }

    fun reload() { loaded = true; _state.value = read() }

    private fun save(p: Progress) {
        _state.value = p
        fun d(s: Step) = p.steps[s].orEmpty().sorted()
        val dto = ProgressDto(p.plans.values.map { PlanDto(it.planId, it.start, it.done.sorted()) }, p.activeDays.sorted(),
            d(Step.READ), d(Step.REFLECT), d(Step.PRAY), d(Step.SHARE), p.chapters.sorted(), p.shares)
        AppFiles.write(FILE, AppJson.encodeToString(ProgressDto.serializer(), dto))
    }

    private fun read(): Progress = runCatching {
        val dto = AppJson.decodeFromString(ProgressDto.serializer(), AppFiles.read(FILE) ?: return Progress())
        Progress(dto.plans.associate { it.id to PlanState(it.id, it.start, it.done.toSet()) }, dto.days.toSet(),
            mapOf(Step.READ to dto.read.toSet(), Step.REFLECT to dto.reflect.toSet(), Step.PRAY to dto.pray.toSet(), Step.SHARE to dto.share.toSet()),
            dto.chapters.toSet(), dto.shares)
    }.getOrDefault(Progress())
}
