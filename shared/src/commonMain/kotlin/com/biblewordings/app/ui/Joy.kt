package com.biblewordings.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.Badges
import com.biblewordings.app.data.BibleRepository
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.ProgressRepository
import com.biblewordings.app.data.Step
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** A moment worth celebrating: a journey step done, a full day, or a new badge. */
data class Celebration(val emoji: String, val en: String, val ta: String, val subEn: String = "", val subTa: String = "", val big: Boolean = false)

/**
 * "Today's journey" (Read → Reflect → Pray → Share), badges and the little celebrations that go with them.
 * Any screen can call [mark]; the overlay in the app root shows the celebration.
 */
object Joy {
    private val scope = MainScope()
    var current by mutableStateOf<Celebration?>(null)
        private set

    fun dismiss() { current = null }

    private fun earnedIds() = Badges.all(ProgressRepository.state.value) { BibleRepository.book(it).chapters }.filter { it.earned }.map { it.id }.toSet()

    fun mark(step: Step) = scope.launch {
        val before = runCatching { earnedIds() }.getOrDefault(emptySet())
        val fresh = ProgressRepository.mark(step)
        val after = runCatching { Badges.all(ProgressRepository.state.value) { BibleRepository.book(it).chapters } }.getOrDefault(emptyList())
        val newBadge = after.firstOrNull { it.earned && it.id !in before }
        val today = ProgressRepository.state.value.todaySteps
        current = when {
            newBadge != null -> Celebration(newBadge.emoji, "New badge: " + newBadge.en, "புதிய பதக்கம்: " + newBadge.ta, newBadge.enHow, newBadge.taHow, big = true)
            fresh && today.size == Step.entries.size -> Celebration("🕊️", "A full day with God!", "தேவனோடு ஒரு முழு நாள்!",
                "You read, reflected, prayed and shared today.", "இன்று வாசித்தீர்கள், சிந்தித்தீர்கள், ஜெபித்தீர்கள், பகிர்ந்தீர்கள்.", big = true)
            fresh -> when (step) {
                Step.READ -> Celebration("📖", "Word received", "வசனம் பெற்றீர்கள்", "Your word for today is read.", "இன்றைய வசனம் வாசிக்கப்பட்டது.")
                Step.REFLECT -> Celebration("✍️", "Reflection saved", "சிந்தனை சேமிக்கப்பட்டது", "Treasure it in your heart.", "உங்கள் இருதயத்தில் வைத்துக்கொள்ளுங்கள்.")
                Step.PRAY -> Celebration("🙏", "Amen!", "ஆமென்!", "God hears you.", "தேவன் உங்கள் ஜெபத்தைக் கேட்கிறார்.")
                Step.SHARE -> Celebration("💌", "Blessing shared", "ஆசீர்வாதம் பகிரப்பட்டது", "Someone will be encouraged today.", "இன்று ஒருவர் உற்சாகம் அடைவார்.")
            }
            else -> null
        } ?: current
    }

    /** A chapter read in the Bible (counts for READ and the Bible progress ring). */
    fun chapter(book: Int, chapter: Int) = scope.launch {
        ProgressRepository.markChapter(book, chapter)
        mark(Step.READ)
    }
}

/** Confetti of gold light with a card in the middle; goes away by itself. */
@Composable
fun CelebrationOverlay(lang: Lang) {
    val c = Joy.current
    val haptic = LocalHapticFeedback.current
    var shown by remember { mutableStateOf<Celebration?>(null) }
    LaunchedEffect(c) {
        if (c == null) return@LaunchedEffect
        shown = c
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        delay(if (c.big) 3200 else 2200)
        Joy.dismiss()
    }
    AnimatedVisibility(c != null, enter = fadeIn(tween(200)), exit = fadeOut(tween(400))) {
        val cel = shown ?: return@AnimatedVisibility
        Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { Joy.dismiss() }, contentAlignment = Alignment.Center) {
            Confetti(cel, Modifier.fillMaxSize())
            AnimatedVisibility(c != null, enter = scaleIn(spring(0.45f, Spring.StiffnessLow), initialScale = 0.6f) + fadeIn(),
                exit = scaleOut(targetScale = 0.9f) + fadeOut()) {
                Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 6.dp, shadowElevation = 12.dp,
                    modifier = Modifier.widthIn(max = 300.dp)) {
                    Column(Modifier.padding(horizontal = 28.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val bounce = remember(cel) { Animatable(0.3f) }
                        LaunchedEffect(cel) { bounce.animateTo(1f, spring(0.35f, Spring.StiffnessLow)) }
                        Text(cel.emoji, fontSize = if (cel.big) 56.sp else 44.sp, modifier = Modifier.graphicsLayer { scaleX = bounce.value; scaleY = bounce.value })
                        Spacer(Modifier.height(6.dp))
                        Text(if (lang == Lang.TA) cel.ta else cel.en, style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        val sub = if (lang == Lang.TA) cel.subTa else cel.subEn
                        if (sub.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(sub, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

private val GOLDS = listOf(Color(0xFFFFD86B), Color(0xFFF2B84B), Color(0xFFFFF1C1), Color(0xFFE8A33D), Color(0xFFFFFFFF), Color(0xFF9BD1FF))

private class Bit(val angle: Float, val speed: Float, val size: Float, val color: Color, val spin: Float, val round: Boolean)

@Composable
private fun Confetti(key: Any, modifier: Modifier) {
    val bits = remember(key) {
        val r = Random(key.hashCode())
        List(70) {
            Bit((r.nextFloat() * 2 * PI).toFloat(), 0.35f + r.nextFloat() * 0.75f, 4f + r.nextFloat() * 7f,
                GOLDS[r.nextInt(GOLDS.size)], r.nextFloat() * 720f - 360f, r.nextBoolean())
        }
    }
    val t = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { t.animateTo(1f, tween(2600, easing = LinearEasing)) }
    Canvas(modifier) {
        val p = t.value
        val dim = Color.Black.copy(alpha = 0.28f * (1f - p * p))
        drawRect(dim)
        val centre = Offset(size.width / 2, size.height * 0.45f)
        // soft halo
        drawCircle(Brush.radialGradient(listOf(Color(0x55FFE29A), Color.Transparent), centre, size.minDimension * (0.3f + 0.4f * p)),
            size.minDimension * (0.3f + 0.4f * p), centre)
        val reach = size.minDimension * 0.75f
        val e = FastOutSlowInEasing.transform(p)
        bits.forEach { b ->
            val d = reach * b.speed * e
            val x = centre.x + cos(b.angle) * d
            val y = centre.y + sin(b.angle) * d + size.height * 0.35f * p * p   // gravity
            val a = (1f - p).coerceIn(0f, 1f)
            val s = b.size * density / 2.5f
            if (b.round) drawCircle(b.color.copy(alpha = a), s, Offset(x, y))
            else {
                val rot = b.spin * p
                val w = s * 1.6f * cos(rot * PI.toFloat() / 180f).let { if (it < 0) -it else it }.coerceAtLeast(0.2f)
                drawRect(b.color.copy(alpha = a), Offset(x - w / 2, y - s / 2), androidx.compose.ui.geometry.Size(w, s))
            }
        }
    }
}

/** Gentle press: shrinks a little while held and springs back; no lingering highlight. */
fun Modifier.bouncyClick(onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(0.5f, Spring.StiffnessMedium))
    this.graphicsLayer { scaleX = scale; scaleY = scale }.clickable(src, LocalIndication.current, onClick = onClick)
}

/** Fades and lifts content in when it first appears; [index] staggers a list of cards. */
fun Modifier.enterUp(index: Int = 0): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(index * 70L); a.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
    this.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 36.dp.toPx() }
}

/** Soft gold glow background for highlighted bits. */
fun Modifier.goldGlow(): Modifier = this.background(Brush.radialGradient(listOf(Color(0x33FFD86B), Color.Transparent)))
