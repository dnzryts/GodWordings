package com.biblewordings.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.Badges
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Progress
import com.biblewordings.app.data.Settings
import com.biblewordings.app.data.Step
import com.biblewordings.app.platform.Time
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------- Sky

private class SkyLook(val top: Color, val mid: Color, val bottom: Color, val night: Boolean, val text: Color)

/** Sky colours for a time of day (hour with fraction). */
private fun skyAt(h: Float): SkyLook {
    val stops = listOf(
        0f to SkyLook(Color(0xFF0B1026), Color(0xFF1B2550), Color(0xFF2E3A6E), true, Color.White),
        5f to SkyLook(Color(0xFF1C2457), Color(0xFF6B4C8A), Color(0xFFF2A07B), true, Color.White),
        7f to SkyLook(Color(0xFF6FA8E0), Color(0xFFF7C59F), Color(0xFFFFE3B3), false, Color(0xFF2B1D0E)),
        10f to SkyLook(Color(0xFF4A90D9), Color(0xFF8CC2F0), Color(0xFFD7ECFF), false, Color(0xFF0E2238)),
        15f to SkyLook(Color(0xFF4A8FD6), Color(0xFF9CC9EE), Color(0xFFFFE9C2), false, Color(0xFF0E2238)),
        17.5f to SkyLook(Color(0xFF3D5A9E), Color(0xFFF0A35E), Color(0xFFFFD27A), false, Color(0xFF2B1600)),
        19f to SkyLook(Color(0xFF2B2B66), Color(0xFF8E4D7E), Color(0xFFF08A5D), true, Color.White),
        20.5f to SkyLook(Color(0xFF0E1433), Color(0xFF26305E), Color(0xFF4A3F78), true, Color.White),
        24f to SkyLook(Color(0xFF0B1026), Color(0xFF1B2550), Color(0xFF2E3A6E), true, Color.White),
    )
    val i = stops.indexOfLast { it.first <= h }.coerceIn(0, stops.size - 2)
    val (h0, a) = stops[i]; val (h1, b) = stops[i + 1]
    val f = ((h - h0) / (h1 - h0)).coerceIn(0f, 1f)
    return SkyLook(lerp(a.top, b.top, f), lerp(a.mid, b.mid, f), lerp(a.bottom, b.bottom, f), if (f < 0.5f) a.night else b.night, if (f < 0.5f) a.text else b.text)
}

/**
 * The top of Today: a little sky that follows the clock (sunrise, day, golden hour, dusk, stars at night),
 * with the greeting, streak and today's journey on it.
 */
@Composable
fun SkyHeader(
    date: String, greeting: String, streak: Int, progress: Progress,
    onStep: (Step) -> Unit, onJourney: () -> Unit,
) {
    val now = Time.now()
    val h = now.hour + now.minute / 60f
    val look = skyAt(h)
    val inf = rememberInfiniteTransition()
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(60000, easing = LinearEasing)))
    val twinkle by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Reverse))
    val glow by inf.animateFloat(0.85f, 1.1f, infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    val stars = remember { val r = Random(7); List(40) { Triple(r.nextFloat(), r.nextFloat() * 0.75f, r.nextFloat()) } }

    Card(Modifier.fillMaxWidth().enterUp(0), shape = RoundedCornerShape(20.dp)) {
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(look.top, look.mid, look.bottom)))) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width; val ht = size.height
                if (look.night) {
                    stars.forEachIndexed { i, (x, y, p) ->
                        val a = 0.35f + 0.65f * ((sin((twinkle + p) * PI.toFloat() * 2 + i) + 1) / 2)
                        drawCircle(Color.White.copy(alpha = a * 0.9f), (1f + p * 1.6f) * density / 2f, Offset(x * w, y * ht))
                    }
                }
                // Sun or moon travels an arc across the sky through the day / night.
                val dayF = ((h - 6f) / 12f)
                val nightF = (((h + 24f - 18f) % 24f) / 12f)
                val f = if (h in 6f..18f) dayF else nightF
                // Kept to the right half so it never sits on the greeting.
                val cx = w * (0.56f + 0.34f * f)
                val cy = ht * (0.46f - 0.26f * sin(f * PI.toFloat()))
                val r = 17.dp.toPx()
                if (h in 6f..18f) {
                    drawCircle(Brush.radialGradient(listOf(Color(0x88FFF1B8), Color.Transparent), Offset(cx, cy), r * 3.4f * glow), r * 3.4f * glow, Offset(cx, cy))
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFBEA), Color(0xFFFFD86B)), Offset(cx, cy), r), r, Offset(cx, cy))
                } else {
                    drawCircle(Brush.radialGradient(listOf(Color(0x55DDE6FF), Color.Transparent), Offset(cx, cy), r * 2.8f * glow), r * 2.8f * glow, Offset(cx, cy))
                    drawCircle(Color(0xFFF4F1E6), r * 0.8f, Offset(cx, cy))
                    drawCircle(look.mid.copy(alpha = 0.95f), r * 0.72f, Offset(cx + r * 0.38f, cy - r * 0.2f))
                }
                // Drifting clouds (soft, translucent)
                val cloud = Color.White.copy(alpha = if (look.night) 0.06f else 0.28f)
                for (k in 0 until 3) {
                    val x = ((drift + k / 3f) % 1f) * (w + 240.dp.toPx()) - 120.dp.toPx()
                    val y = ht * (0.18f + 0.16f * k)
                    val s = (0.8f + 0.25f * k) * 1.dp.toPx()
                    drawOval(cloud, Offset(x, y), Size(110 * s, 26 * s))
                    drawOval(cloud, Offset(x + 22 * s, y - 12 * s), Size(60 * s, 30 * s))
                }
                // Light rays
                if (!look.night) for (k in 0 until 5) {
                    val ang = -0.9f + k * 0.35f
                    drawLine(Color.White.copy(alpha = 0.06f), Offset(cx, cy), Offset(cx + cos(ang) * w, cy + sin(ang + 1.6f) * ht), 18.dp.toPx())
                }
                // A few birds gliding by in daylight
                if (!look.night) for (k in 0 until 3) {
                    val bx = ((drift * 1.6f + k * 0.13f) % 1f) * (w + 80.dp.toPx()) - 40.dp.toPx()
                    val by = ht * (0.22f + 0.06f * k) + sin((drift * 40f + k) * 2f) * 3.dp.toPx()
                    val span = (6f - k).dp.toPx()
                    val flap = sin(drift * 300f + k * 2f) * span * 0.35f
                    val bird = Color(0xFF233247).copy(alpha = 0.45f)
                    drawLine(bird, Offset(bx - span, by - flap), Offset(bx, by), 1.4.dp.toPx(), StrokeCap.Round)
                    drawLine(bird, Offset(bx, by), Offset(bx + span, by - flap), 1.4.dp.toPx(), StrokeCap.Round)
                }
                // Rolling hills along the bottom, two layers for depth
                fun hill(base: Float, amp: Float, phase: Float, color: Color) {
                    val path = androidx.compose.ui.graphics.Path()
                    path.moveTo(0f, ht)
                    val steps = 24
                    for (i in 0..steps) {
                        val x = w * i / steps
                        path.lineTo(x, ht * base - amp * sin(i / steps.toFloat() * PI.toFloat() * 2.2f + phase))
                    }
                    path.lineTo(w, ht); path.close()
                    drawPath(path, color)
                }
                val far = if (look.night) Color(0xFF1A2348) else lerp(look.bottom, Color(0xFF7FA77E), 0.45f)
                val near = if (look.night) Color(0xFF111833) else lerp(look.bottom, Color(0xFF4F8A5E), 0.6f)
                hill(0.80f, 10.dp.toPx(), 0.6f, far.copy(alpha = 0.55f))
                hill(0.88f, 8.dp.toPx(), 2.4f, near.copy(alpha = 0.6f))
            }
            Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(date, style = MaterialTheme.typography.labelLarge, color = look.text.copy(alpha = 0.85f))
                        Text(greeting, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = look.text)
                    }
                    Surface(color = Color.White.copy(alpha = 0.22f), shape = RoundedCornerShape(50), modifier = Modifier.bouncyClick(onJourney)) {
                        Text(if (streak > 0) "🔥 $streak" else "🌱", Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            fontWeight = FontWeight.Bold, color = look.text)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Surface(
                    color = Color.White.copy(alpha = if (look.night) 0.10f else 0.32f),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = if (look.night) 0.14f else 0.45f)),
                ) {
                Column(Modifier.padding(top = 10.dp, bottom = 4.dp)) {
                JourneyRow(progress, look.text, onStep)
                val n = progress.todaySteps.size
                Text(
                    when (n) {
                        0 -> tr("Today's journey · tap a step to begin", "இன்றைய பயணம் · தொடங்க ஒரு படியைத் தொடவும்")
                        4 -> tr("A full day with God ✨ · see my journey", "தேவனோடு முழு நாள் ✨ · என் பயணம்")
                        else -> trf("Today's journey · {0} of 4 · see my journey", "இன்றைய பயணம் · {0} / 4 · என் பயணம்", n)
                    },
                    style = MaterialTheme.typography.labelSmall, color = look.text.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth().bouncyClick(onJourney).padding(vertical = 4.dp), textAlign = TextAlign.Center,
                )
                }
                }
            }
        }
    }
}

private fun stepIcon(s: Step) = when (s) { Step.READ -> "📖"; Step.REFLECT -> "✍️"; Step.PRAY -> "🙏"; Step.SHARE -> "💌" }

@Composable
private fun stepName(s: Step) = when (s) {
    Step.READ -> tr("Read", "வாசி"); Step.REFLECT -> tr("Reflect", "சிந்தி")
    Step.PRAY -> tr("Pray", "ஜெபி"); Step.SHARE -> tr("Share", "பகிர்")
}

/** Four glowing steps joined by a line that fills with gold as the day goes on. */
@Composable
private fun JourneyRow(progress: Progress, ink: Color, onStep: (Step) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val done = progress.todaySteps
    val next = Step.entries.firstOrNull { it !in done }
    val fill by animateFloatAsState(Step.entries.indexOfLast { it in done }.let { if (it < 0) 0f else it / 3f },
        spring(0.7f, Spring.StiffnessVeryLow))
    val pulse by rememberInfiniteTransition().animateFloat(1f, 1.08f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    Box(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(42.dp)) {
            val y = 21.dp.toPx()
            val x0 = size.width / 8; val x1 = size.width * 7 / 8
            drawLine(ink.copy(alpha = 0.25f), Offset(x0, y), Offset(x1, y), 3.dp.toPx(), StrokeCap.Round)
            drawLine(Color(0xFFFFD86B), Offset(x0, y), Offset(x0 + (x1 - x0) * fill, y), 3.dp.toPx(), StrokeCap.Round)
        }
        Row(Modifier.fillMaxWidth()) {
            Step.entries.forEach { st ->
                val isDone = st in done
                val bg by animateColorAsState(if (isDone) Color(0xFFFFD86B) else Color.White.copy(alpha = 0.25f), tween(500))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(42.dp).scale(if (st == next) pulse else 1f).clip(CircleShape).background(bg)
                            .border(2.dp, if (isDone) Color(0xFFFFF3C4) else ink.copy(alpha = 0.35f), CircleShape)
                            .bouncyClick { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onStep(st) },
                        contentAlignment = Alignment.Center,
                    ) { Text(if (isDone) "✓" else stepIcon(st), fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        color = if (isDone) Color(0xFF5A3D00) else Color.Unspecified) }
                    Spacer(Modifier.height(3.dp))
                    Text(stepName(st), style = MaterialTheme.typography.labelSmall, color = ink, fontWeight = if (isDone) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

/** Short reflection on today's verse, kept as the verse's note. */
@Composable
fun ReflectDialog(title: String, verse: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var draft by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("✍️ " + tr("Reflect", "சிந்தியுங்கள்")) },
        text = {
            Column {
                Text("“$verse”", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text("— $title", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(draft, { draft = it }, Modifier.fillMaxWidth().height(150.dp),
                    placeholder = { Text(tr("What is God saying to you today? One thing to thank Him for?",
                        "இன்று தேவன் உங்களுக்குச் சொல்வது என்ன? அவருக்கு நன்றி சொல்ல ஒரு காரியம்?")) })
            }
        },
        confirmButton = { TextButton(onClick = { onSave(draft) }, enabled = draft.isNotBlank()) { Text(tr("Save", "சேமி")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "ரத்து")) } },
    )
}

// ---------------------------------------------------------------- My journey page

@Composable
fun JourneyScreen(state: AppState, s: Settings) {
    val p by state.progress.state.collectAsState()
    val chaptersOf: (Int) -> Int = { state.bible.book(it).chapters }
    val total = (1..66).sumOf(chaptersOf)
    val read = p.chapters.size
    val otTotal = (1..39).sumOf(chaptersOf)
    val ot = p.chapters.count { (it.substringBefore(':').toIntOrNull() ?: 0) <= 39 }
    val nt = read - ot
    val badges = remember(p) { Badges.all(p, chaptersOf) }
    val best = remember(p.activeDays) { Badges.bestStreak(p.activeDays) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        // Streak + ring
        Card(Modifier.fillMaxWidth().enterUp(0), shape = RoundedCornerShape(24.dp)) {
            Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFF2A1F4E), Color(0xFF6A3D6E), Color(0xFFC77D4A))))) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("🔥 ${p.streak}", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                        Text(tr("day streak", "நாள் தொடர்ச்சி"), color = Color.White.copy(alpha = 0.85f))
                        Spacer(Modifier.height(8.dp))
                        Text(trf("Best: {0} days", "சிறந்தது: {0} நாட்கள்", best), color = Color(0xFFFFE6A8), style = MaterialTheme.typography.labelLarge)
                        Text(trf("{0} days with God", "தேவனோடு {0} நாட்கள்", p.activeDays.size), color = Color(0xFFFFE6A8), style = MaterialTheme.typography.labelLarge)
                    }
                    BibleRing(ot / otTotal.toFloat(), nt / (total - otTotal).toFloat(), read, total)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("📅 " + tr("Last 16 weeks", "கடந்த 16 வாரங்கள்"), fontWeight = FontWeight.SemiBold, modifier = Modifier.enterUp(1))
        Spacer(Modifier.height(8.dp))
        Card(Modifier.fillMaxWidth().enterUp(1)) { Column(Modifier.padding(14.dp)) { DaysGrid(p); Legend() } }

        Spacer(Modifier.height(16.dp))
        Text("🏅 " + tr("Badges", "பதக்கங்கள்"), fontWeight = FontWeight.SemiBold, modifier = Modifier.enterUp(2))
        Spacer(Modifier.height(8.dp))
        badges.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { b -> BadgeCard(b, s.lang, Modifier.weight(1f).enterUp(3 + row)) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(trf("{0} verses shared · {1} prayer days · {2} reflections",
            "{0} வசனங்கள் பகிர்ந்தது · {1} ஜெப நாட்கள் · {2} சிந்தனைகள்",
            p.shares, p.days(Step.PRAY).size, p.days(Step.REFLECT).size),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BibleRing(ot: Float, nt: Float, read: Int, total: Int) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 11.dp.toPx()
            fun ring(inset: Float, frac: Float, c: Color) {
                val tl = Offset(inset + sw / 2, inset + sw / 2)
                val sz = Size(size.width - 2 * inset - sw, size.height - 2 * inset - sw)
                drawArc(Color.White.copy(alpha = 0.18f), -90f, 360f, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
                drawArc(c, -90f, 360f * frac * a.value, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
            }
            ring(0f, ot.coerceAtLeast(0.004f), Color(0xFFFFD86B))
            ring(sw + 4.dp.toPx(), nt.coerceAtLeast(0.004f), Color(0xFF9BD1FF))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val pct = if (total == 0) 0 else (read * 100f / total * a.value).toInt()
            Text("$pct%", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(tr("Bible", "வேதம்"), color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun DaysGrid(p: Progress) {
    val today = Time.today()
    val weeks = 16
    // Start on the Sunday 15 weeks before this week's Sunday.
    val dow = today.dayOfWeek.ordinal.let { (it + 1) % 7 } // Sunday = 0
    val start = Time.plusDays(today, -(dow + 7 * (weeks - 1)))
    val gold = Color(0xFFE8A33D)
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.fillMaxWidth().aspectRatio(weeks / 7f)) {
        val cell = size.width / weeks
        val gap = cell * 0.16f
        for (w in 0 until weeks) for (d in 0 until 7) {
            val date = Time.plusDays(start, w * 7 + d)
            if (date > today) continue
            val k = date.toString()
            val n = Step.entries.count { k in p.days(it) } + if (Step.entries.none { k in p.days(it) } && k in p.activeDays) 1 else 0
            val c = if (n == 0) empty else gold.copy(alpha = 0.25f + 0.75f * n / 4f)
            drawRoundRect(c, Offset(w * cell + gap / 2, d * cell + gap / 2), Size(cell - gap, cell - gap),
                androidx.compose.ui.geometry.CornerRadius(cell * 0.22f))
            if (date == today) drawRoundRect(Color(0xFFFFD86B), Offset(w * cell + gap / 2, d * cell + gap / 2), Size(cell - gap, cell - gap),
                androidx.compose.ui.geometry.CornerRadius(cell * 0.22f), style = Stroke(1.5.dp.toPx()))
        }
    }
}

@Composable
private fun Legend() {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
        Text(tr("Less", "குறைவு"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        (0..4).forEach { n ->
            Box(Modifier.padding(horizontal = 2.dp).size(12.dp).clip(RoundedCornerShape(3.dp))
                .background(if (n == 0) MaterialTheme.colorScheme.surfaceVariant else Color(0xFFE8A33D).copy(alpha = 0.25f + 0.75f * n / 4f)))
        }
        Spacer(Modifier.width(6.dp))
        Text(tr("All 4 steps", "4 படிகளும்"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BadgeCard(b: Badges.Badge, lang: Lang, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(
                if (b.earned) Brush.radialGradient(listOf(Color(0xFFFFF1C1), Color(0xFFFFD86B), Color(0xFFE8A33D)))
                else Brush.radialGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))),
                contentAlignment = Alignment.Center) {
                Text(if (b.earned) b.emoji else "🔒", fontSize = 26.sp, modifier = Modifier.then(if (b.earned) Modifier else Modifier.scale(0.8f)))
            }
            Spacer(Modifier.height(6.dp))
            Text(if (lang == Lang.TA) b.ta else b.en, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge)
            Text(if (lang == Lang.TA) b.taHow else b.enHow, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            if (!b.earned) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { b.progress }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
            }
        }
    }
}
