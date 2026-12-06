package com.biblewordings.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.AvatarStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Symbols for the ready-made avatars, and soft background colours for them. */
val AVATAR_SYMBOLS = listOf("✝", "🕊", "📖", "🙏", "⛪", "🐑", "🌿", "⭐", "❤", "🕯", "👑", "🌅")
val AVATAR_COLORS = listOf(
    Color(0xFF2E86C1), Color(0xFF13897F), Color(0xFFD27A45), Color(0xFF5B8A42),
    Color(0xFF8E5BB5), Color(0xFFC2185B), Color(0xFFE0A526), Color(0xFF455A64),
)

/** Profile picture: the saved photo, a symbol avatar, or the first letter of the name. */
@Composable
fun AvatarView(avatar: String, name: String, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    when {
        avatar.startsWith("photo:") -> {
            val img by produceState<ImageBitmap?>(null, avatar) {
                value = withContext(Dispatchers.IO) {
                    runCatching { BitmapFactory.decodeFile(AvatarStore.file(ctx).path)?.asImageBitmap() }.getOrNull()
                }
            }
            val b = img
            if (b != null) Image(b, null, modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
            else Initials(name, size, modifier)
        }
        avatar.startsWith("emoji:") -> {
            val parts = avatar.split(":")
            val symbol = parts.getOrNull(1) ?: "✝"
            val color = AVATAR_COLORS.getOrElse(parts.getOrNull(2)?.toIntOrNull() ?: 0) { AVATAR_COLORS[0] }
            Box(modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                Text(symbol, fontSize = (size.value * 0.5f).sp, color = Color.White)
            }
        }
        else -> Initials(name, size, modifier)
    }
}

@Composable
private fun Initials(name: String, size: Dp, modifier: Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(BrandBlue), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase().ifBlank { "🙏" }, color = Color.White, fontSize = (size.value * 0.42f).sp)
    }
}

/** Choose a photo, take one, pick a symbol avatar, or remove the picture. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AvatarPicker(
    current: String,
    onGallery: () -> Unit, onCamera: () -> Unit,
    onSymbol: (String) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Profile picture", "சுயவிவரப் படம்")) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onGallery) { Icon(Icons.Filled.PhotoLibrary, null); Spacer(Modifier.width(6.dp)); Text(tr("Gallery", "கேலரி")) }
                    OutlinedButton(onClick = onCamera) { Icon(Icons.Filled.PhotoCamera, null); Spacer(Modifier.width(6.dp)); Text(tr("Camera", "கேமரா")) }
                }
                Spacer(Modifier.height(16.dp))
                Text(tr("Or choose an avatar", "அல்லது ஒரு அவதாரத்தைத் தேர்ந்தெடுங்கள்"), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AVATAR_SYMBOLS.forEachIndexed { i, sym ->
                        val value = "emoji:$sym:${i % AVATAR_COLORS.size}"
                        AvatarView(value, "", 48.dp,
                            Modifier.clip(CircleShape)
                                .then(if (current == value) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { onSymbol(value) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done", "சரி")) } },
        dismissButton = { if (current.isNotBlank()) TextButton(onClick = onRemove) { Text(tr("Remove", "நீக்கு")) } },
    )
}
