package com.biblewordings.app.ui

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import com.biblewordings.app.platform.LocalPlatform

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import com.biblewordings.app.platform.Platform
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Topic
import com.biblewordings.app.data.Verse

/** The "picture card": a verse over an illustrated background. */
@Composable
fun VerseCard(
    verse: Verse,
    topic: Topic,
    lang: Lang,
    showBoth: Boolean,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    minHeight: Dp = 360.dp,
    modifier: Modifier = Modifier,
    second: Lang = if (lang == Lang.EN) Lang.TA else Lang.EN,
) {
    val other = second
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(24.dp))
    ) {
        SceneBackground(topic.scene, Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color.White.copy(alpha = 0.22f), shape = RoundedCornerShape(50)) {
                    Text(
                        topic.name(lang), color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onFavorite) {
                    Icon(
                        if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favourite", tint = if (isFavorite) Color(0xFFFF8A9A) else Color.White,
                    )
                }
                IconButton(onClick = onShare) { Icon(Icons.Filled.Share, "Share", tint = Color.White) }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "“" + verse.text(lang) + "”",
                color = Color.White, textAlign = TextAlign.Center,
                fontSize = if (lang == Lang.TA) 19.sp else 22.sp,
                lineHeight = if (lang == Lang.TA) 30.sp else 32.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth(),
            )
            if (showBoth) {
                Spacer(Modifier.height(14.dp))
                Text(
                    verse.text(other), color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center, fontStyle = FontStyle.Italic,
                    fontSize = 15.sp, lineHeight = 23.sp, modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "— " + verse.ref(lang) + if (showBoth) "  •  " + verse.ref(other) else "",
                color = Color.White, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(top = 8.dp, bottom = 8.dp),
    )
}

@Composable
fun EmptyState(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun shareText(text: String) = Platform.services.shareText(text)

fun shareVerse(v: Verse, lang: Lang, both: Boolean, second: Lang = if (lang == Lang.EN) Lang.TA else Lang.EN) {
    val other = second
    val body = buildString {
        append("“").append(v.text(lang)).append("”\n— ").append(v.ref(lang))
        if (both) append("\n\n“").append(v.text(other)).append("”\n— ").append(v.ref(other))
        append("\n\n📖 Bible Wordings")
    }
    shareText(body)
}

/** Material time picker in a dialog (works on Android and iPhone). */
@Composable
fun TimePickDialog(initialHour: Int, initialMinute: Int, onPicked: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    val st = rememberTimePickerState(initialHour, initialMinute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onPicked(st.hour, st.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "ரத்து")) } },
        text = { TimePicker(st) },
    )
}

/** Material date picker in a dialog. Dates are yyyy-MM-dd. */
@Composable
fun DatePickDialog(initial: kotlinx.datetime.LocalDate, onPicked: (kotlinx.datetime.LocalDate) -> Unit, onDismiss: () -> Unit) {
    val startMillis = initial.atStartOfDayIn(kotlinx.datetime.TimeZone.UTC).toEpochMilliseconds()
    val st = rememberDatePickerState(initialSelectedDateMillis = startMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                st.selectedDateMillis?.let { ms ->
                    onPicked(kotlinx.datetime.Instant.fromEpochMilliseconds(ms).toLocalDateTime(kotlinx.datetime.TimeZone.UTC).date)
                }
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "ரத்து")) } },
    ) { DatePicker(st) }
}

/** Back button / gesture handling (Android's back; a no-op on iPhone, which uses on-screen back buttons). */
@Composable
fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit) = LocalPlatform.current.BackHandler(enabled, onBack)


/** Bottom menu as a floating rounded bar with side margins. */
@Composable
fun FloatingNavBar(items: List<Pair<androidx.compose.ui.graphics.vector.ImageVector, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp), color = cs.surfaceContainerHigh,
            shadowElevation = 12.dp, tonalElevation = 2.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
        ) {
            // One highlight pill that slides to the chosen item (no per-button ripple, which could leave two looking selected).
            val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.height(66.dp).padding(horizontal = 6.dp)) {
                val itemW = maxWidth / items.size
                val pillX by androidx.compose.animation.core.animateDpAsState(
                    itemW * selected,
                    androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 400f), label = "navPill",
                )
                Box(
                    Modifier.offset(x = pillX).width(itemW).fillMaxHeight().padding(horizontal = 2.dp, vertical = 5.dp)
                        .clip(RoundedCornerShape(24.dp)).background(cs.primaryContainer)
                )
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    items.forEachIndexed { i, (icon, label) ->
                        val sel = i == selected
                        val fg by androidx.compose.animation.animateColorAsState(if (sel) cs.onPrimaryContainer else cs.onSurfaceVariant, label = "navFg")
                        val scale by androidx.compose.animation.core.animateFloatAsState(
                            if (sel) 1.12f else 1f,
                            androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f), label = "navIcon",
                        )
                        Column(
                            Modifier.weight(1f).fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    if (i != selected) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    onSelect(i)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(icon, label, tint = fg, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale })
                            Text(label, style = MaterialTheme.typography.labelSmall, color = fg, maxLines = 1,
                                fontWeight = if (sel) androidx.compose.ui.text.font.FontWeight.SemiBold else null,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Leaves room for the on-screen keyboard, but only for the part of it that actually covers this
 * view (plain imePadding() counts the bottom menu and system bar again and squeezes chats).
 */
@Composable
fun Modifier.keyboardPadding(): Modifier {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val ime = WindowInsets.ime.getBottom(density)
    val windowHeight = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
    var gap by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val pad = (ime - gap).coerceAtLeast(0)
    return this
        .onGloballyPositioned { gap = (windowHeight - it.boundsInWindow().bottom).toInt().coerceAtLeast(0) }
        .padding(bottom = with(density) { pad.toDp() })
}
