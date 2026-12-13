package com.biblewordings.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Topic
import com.biblewordings.app.data.Verse
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/** One day in the deck. */
data class DeckVerse(val verse: Verse, val topic: Topic, val favorite: Boolean)

/**
 * The daily verse as a swipeable deck: today first, swipe right for earlier days.
 * Each card animates its scene, writes the verse in word by word, flips on tap and hearts on double-tap.
 */
@Composable
fun DailyVerseDeck(
    days: Int,
    lang: Lang,
    second: Lang,
    showBoth: Boolean,
    minHeight: Dp,
    dayLabel: @Composable (Int) -> String,
    load: @Composable (Int) -> DeckVerse?,
    onFavorite: (Int) -> Unit,
    onShare: (page: Int, lang: Lang) -> Unit,
    onOpen: (Int) -> Unit,
    onCopy: (page: Int, lang: Lang) -> Unit,
) {
    val pager = rememberPagerState { days }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    Column {
        HorizontalPager(
            pager,
            reverseLayout = true, // earlier days sit to the left, like turning back a calendar
            pageSpacing = 14.dp,
            contentPadding = PaddingValues(horizontal = 0.dp),
            beyondViewportPageCount = 1,
            verticalAlignment = Alignment.Top,
        ) { page ->
            val item = load(page)
            Box(
                Modifier.graphicsLayer {
                    val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
                    val d = abs(off).coerceIn(0f, 1f)
                    scaleX = 1f - 0.08f * d
                    scaleY = 1f - 0.08f * d
                    alpha = 1f - 0.35f * d
                    rotationY = off.coerceIn(-1f, 1f) * 10f
                    cameraDistance = 14f * density
                }
            ) {
                if (item == null) {
                    Box(Modifier.fillMaxWidth().height(minHeight), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    AnimatedVerseCard(
                        item, lang, second, showBoth, minHeight,
                        active = pager.settledPage == page,
                        onFavorite = { onFavorite(page) },
                        onShare = { l -> onShare(page, l) },
                        onOpen = { onOpen(page) },
                        onCopy = { l -> onCopy(page, l) },
                    )
                }
            }
        }

        // Day label + dots (today is the right-most dot)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val current = pager.currentPage
            Text(
                dayLabel(current),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(50))
                    .clickable(enabled = current != 0) { scope.launch { pager.animateScrollToPage(0) } }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in days - 1 downTo 0) {
                    val selected = i == current
                    val w by animateFloatAsState(if (selected) 18f else 6f, label = "dot")
                    Box(
                        Modifier.height(6.dp).width(w.dp).clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                            .clickable { scope.launch { pager.animateScrollToPage(i) } }
                    )
                }
            }
        }
        Text(
            tr("Tap to flip · Double-tap to ♥ · Swipe for earlier days",
                "தொட்டால் திரும்பும் · இருமுறை தொட்டால் ♥ · முந்தைய நாட்களுக்கு நகர்த்தவும்"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun AnimatedVerseCard(
    item: DeckVerse,
    lang: Lang,
    second: Lang,
    showBoth: Boolean,
    minHeight: Dp,
    active: Boolean,
    onFavorite: () -> Unit,
    /** Called with the language on screen: the front's, or the back's second language. */
    onShare: (Lang) -> Unit,
    onOpen: () -> Unit,
    onCopy: (Lang) -> Unit,
) {
    val verse = item.verse
    val other = second
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    var flipped by remember(verse.id) { mutableStateOf(false) }
    val rot by animateFloatAsState(
        if (flipped) 180f else 0f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow), label = "flip",
    )
    val showBack = rot > 90f

    // Word-by-word reveal, the first time the card is the one in view.
    val text = "“" + verse.text(lang) + "”"
    val words = remember(text) { text.split(' ').filter { it.isNotEmpty() } }
    val reveal = remember(verse.id, lang) { Animatable(0f) }
    LaunchedEffect(verse.id, lang, active) {
        if (active && reveal.value < words.size + 2f) {
            reveal.animateTo(words.size + 2f, tween(min(3200, 500 + words.size * 85), easing = LinearEasing))
        }
    }

    // Heart burst for double-tap, and a bounce on the heart icon.
    val burst = remember { Animatable(0f) }
    val heart = remember { Animatable(1f) }
    var lastFav by remember(verse.id) { mutableStateOf(item.favorite) }
    LaunchedEffect(item.favorite) {
        if (item.favorite != lastFav) {
            lastFav = item.favorite
            heart.snapTo(0.6f)
            heart.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
        }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .graphicsLayer { rotationY = rot; cameraDistance = 14f * density }
            .clip(RoundedCornerShape(24.dp))
            .pointerInput(verse.id, item.favorite) {
                detectTapGestures(
                    onTap = { flipped = !flipped },
                    onDoubleTap = {
                        if (!item.favorite) onFavorite()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch { burst.snapTo(0f); burst.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
                    },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCopy(lang)
                    },
                )
            }
    ) {
        SceneBackground(item.topic.scene, Modifier.matchParentSize(), animate = active && !showBack)
        if (showBack) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)))

        // Both faces are laid out so the card keeps one height while it turns; only one is visible.
        Column(Modifier.fillMaxWidth().padding(20.dp).graphicsLayer { alpha = if (showBack) 0f else 1f }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color.White.copy(alpha = 0.22f), shape = RoundedCornerShape(50)) {
                    Text(
                        item.topic.name(lang), color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onFavorite, enabled = !showBack) {
                    Icon(
                        if (item.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favourite", tint = if (item.favorite) Color(0xFFFF8A9A) else Color.White,
                        modifier = Modifier.graphicsLayer { scaleX = heart.value; scaleY = heart.value },
                    )
                }
                IconButton(onClick = { onShare(lang) }, enabled = !showBack) { Icon(Icons.Filled.Share, "Share", tint = Color.White) }
            }
            Spacer(Modifier.height(24.dp))
            val shown = reveal.value
            Text(
                buildAnnotatedString {
                    words.forEachIndexed { i, w ->
                        val a = (shown - i).coerceIn(0f, 1f)
                        withStyle(SpanStyle(color = Color.White.copy(alpha = a))) { append(w) }
                        if (i < words.lastIndex) append(' ')
                    }
                },
                textAlign = TextAlign.Center,
                fontSize = if (lang == Lang.TA) 19.sp else 22.sp,
                lineHeight = if (lang == Lang.TA) 30.sp else 32.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth(),
            )
            val tail = (shown - words.size).coerceIn(0f, 1f)
            if (showBoth) {
                Spacer(Modifier.height(14.dp))
                Text(
                    verse.text(other), color = Color.White.copy(alpha = 0.85f * tail),
                    textAlign = TextAlign.Center, fontStyle = FontStyle.Italic,
                    fontSize = 15.sp, lineHeight = 23.sp, modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "— " + verse.ref(lang) + if (showBoth) "  •  " + verse.ref(other) else "",
                color = Color.White.copy(alpha = tail), fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().graphicsLayer { translationY = (1f - tail) * 12f * density },
            )
        }

        // Back face: the verse in the other language and quick actions.
        Column(
            Modifier.matchParentSize().padding(20.dp).graphicsLayer { rotationY = 180f; alpha = if (showBack) 1f else 0f },
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                other.label,
                color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "“" + verse.text(other) + "”", color = Color.White, textAlign = TextAlign.Center,
                fontSize = if (other == Lang.TA) 17.sp else 19.sp, lineHeight = if (other == Lang.TA) 27.sp else 28.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(10.dp))
            Text("— " + verse.ref(other), color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(22.dp))
            // Three equal buttons on one line, whatever the language or screen width.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BackAction(Icons.AutoMirrored.Filled.MenuBook, tr("Read", "வாசி"), showBack, onOpen, Modifier.weight(1f))
                BackAction(Icons.Filled.ContentCopy, tr("Copy", "நகல்"), showBack, { onCopy(other) }, Modifier.weight(1f))
                BackAction(Icons.Filled.Share, tr("Share", "பகிர்"), showBack, { onShare(other) }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Text(tr("Tap to turn back", "திருப்ப தொடவும்"), color = Color.White.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodySmall)
        }

        // Big heart that pops and floats away on double-tap.
        val b = burst.value
        if (b > 0f && b < 1f) {
            val pop = if (b < 0.35f) b / 0.35f else 1f
            val scale = 0.3f + 1.1f * pop - 0.15f * ((b - 0.35f).coerceAtLeast(0f))
            val fade = if (b < 0.55f) 1f else 1f - (b - 0.55f) / 0.45f
            Icon(
                Icons.Filled.Favorite, null, tint = Color(0xFFFF8A9A),
                modifier = Modifier.align(Alignment.Center).size(110.dp).graphicsLayer {
                    scaleX = scale; scaleY = scale; alpha = fade
                    translationY = -(b * b) * 120f * density
                },
            )
        }
    }
}

@Composable
private fun BackAction(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = Color.White.copy(alpha = 0.2f), shape = RoundedCornerShape(50),
        modifier = modifier.clip(RoundedCornerShape(50)).clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}
