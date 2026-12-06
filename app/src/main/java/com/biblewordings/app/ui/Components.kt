package com.biblewordings.app.ui

import android.content.Context
import android.content.Intent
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
import androidx.compose.material3.Icon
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
) {
    val other = if (lang == Lang.EN) Lang.TA else Lang.EN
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

fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun shareVerse(context: Context, v: Verse, lang: Lang, both: Boolean) {
    val other = if (lang == Lang.EN) Lang.TA else Lang.EN
    val body = buildString {
        append("“").append(v.text(lang)).append("”\n— ").append(v.ref(lang))
        if (both) append("\n\n“").append(v.text(other)).append("”\n— ").append(v.ref(other))
        append("\n\n📖 Bible Wordings")
    }
    shareText(context, body)
}
