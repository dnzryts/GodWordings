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

data class Progress(
    val plans: Map<String, PlanState> = emptyMap(),
    val activeDays: Set<String> = emptySet(),   // yyyy-MM-dd on which the user read or prayed
) {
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
@Serializable private data class ProgressDto(val plans: List<PlanDto> = emptyList(), val days: List<String> = emptyList())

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

    fun reload() { loaded = true; _state.value = read() }

    private fun save(p: Progress) {
        _state.value = p
        val dto = ProgressDto(p.plans.values.map { PlanDto(it.planId, it.start, it.done.sorted()) }, p.activeDays.sorted())
        AppFiles.write(FILE, AppJson.encodeToString(ProgressDto.serializer(), dto))
    }

    private fun read(): Progress = runCatching {
        val dto = AppJson.decodeFromString(ProgressDto.serializer(), AppFiles.read(FILE) ?: return Progress())
        Progress(dto.plans.associate { it.id to PlanState(it.id, it.start, it.done.toSet()) }, dto.days.toSet())
    }.getOrDefault(Progress())
}
