package com.biblewordings.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class PlanState(val planId: String, val start: String, val done: Set<Int>) {
    /** 1-based day the plan is on today (by calendar), capped at the plan length. */
    fun today(length: Int): Int =
        (ChronoUnit.DAYS.between(LocalDate.parse(start), LocalDate.now()).toInt() + 1).coerceIn(1, length)
}

data class Progress(
    val plans: Map<String, PlanState> = emptyMap(),
    val activeDays: Set<String> = emptySet(),   // yyyy-MM-dd on which the user read or prayed
) {
    /** Days in a row with activity, ending today (or yesterday if nothing yet today). */
    val streak: Int get() {
        var d = LocalDate.now()
        if (d.toString() !in activeDays) d = d.minusDays(1)
        var n = 0
        while (d.toString() in activeDays) { n++; d = d.minusDays(1) }
        return n
    }
}

/** Reading-plan progress and the reading/prayer streak, stored as progress.json. */
class ProgressRepository private constructor(private val file: File) {
    private val _state = MutableStateFlow(read())
    val state: StateFlow<Progress> = _state

    suspend fun startPlan(id: String) = save(_state.value.let {
        it.copy(plans = it.plans + (id to PlanState(id, LocalDate.now().toString(), emptySet())))
    })

    suspend fun stopPlan(id: String) = save(_state.value.let { it.copy(plans = it.plans - id) })

    suspend fun setDayDone(id: String, day: Int, done: Boolean) {
        val p = _state.value.plans[id] ?: return
        val next = p.copy(done = if (done) p.done + day else p.done - day)
        save(_state.value.copy(plans = _state.value.plans + (id to next)))
        if (done) markActive()
    }

    suspend fun markActive() {
        val today = LocalDate.now().toString()
        if (today in _state.value.activeDays) return
        val cutoff = LocalDate.now().minusDays(400).toString()
        save(_state.value.copy(activeDays = (_state.value.activeDays + today).filter { it >= cutoff }.toSet()))
    }

    fun reload() { _state.value = read() }

    private suspend fun save(p: Progress) {
        _state.value = p
        withContext(Dispatchers.IO) { JsonFiles.write(file, toJson(p).toString()) }
    }

    private fun read(): Progress {
        val text = JsonFiles.read(file) ?: return Progress()
        return runCatching {
            val o = JSONObject(text)
            val plansArr = o.optJSONArray("plans") ?: JSONArray()
            val plans = (0 until plansArr.length()).map { i ->
                val p = plansArr.getJSONObject(i)
                val d = p.optJSONArray("done") ?: JSONArray()
                PlanState(p.getString("id"), p.getString("start"), (0 until d.length()).map { d.getInt(it) }.toSet())
            }.associateBy { it.planId }
            val days = o.optJSONArray("days") ?: JSONArray()
            Progress(plans, (0 until days.length()).map { days.getString(it) }.toSet())
        }.getOrDefault(Progress())
    }

    private fun toJson(p: Progress) = JSONObject().apply {
        put("plans", JSONArray().apply {
            p.plans.values.forEach { s ->
                put(JSONObject().put("id", s.planId).put("start", s.start).put("done", JSONArray(s.done.sorted())))
            }
        })
        put("days", JSONArray(p.activeDays.sorted()))
    }

    companion object {
        const val FILE = "progress.json"
        @Volatile private var instance: ProgressRepository? = null
        fun get(context: Context): ProgressRepository = instance ?: synchronized(this) {
            instance ?: ProgressRepository(File(context.applicationContext.filesDir, FILE)).also { instance = it }
        }
    }
}
