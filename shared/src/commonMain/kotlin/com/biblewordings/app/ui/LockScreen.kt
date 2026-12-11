package com.biblewordings.app.ui

import com.biblewordings.app.data.pick
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.Lang

/** Shown while the app lock is on; asks for fingerprint (or the phone's PIN/pattern). */
@Composable
fun LockScreen(lang: Lang, autoPrompt: Boolean, onUnlock: () -> Unit) {
    val lg = lang; val ta = lg == Lang.TA
    LaunchedEffect(autoPrompt) { if (autoPrompt) onUnlock() }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0F3F60), Color(0xFF2E86C1))))
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("✝", color = Color(0xFFFFD54F), fontSize = 56.sp)
        Spacer(Modifier.height(12.dp))
        Text("Bible Wordings", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(pick(lg, "Locked", "பூட்டப்பட்டுள்ளது"), color = Color.White.copy(alpha = 0.8f))
        Spacer(Modifier.height(40.dp))
        Button(
            onClick = onUnlock,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD54F), contentColor = Color(0xFF0F3F60)),
        ) {
            Icon(Icons.Filled.Fingerprint, null, Modifier.size(22.dp))
            Text("  " + pick(lg, "Unlock", "திற"), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            pick(lg, "Use your fingerprint, or your phone's PIN or pattern", "கைரேகை அல்லது உங்கள் ஃபோன் PIN / பேட்டர்ன் பயன்படுத்துங்கள்"),
            color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center, fontSize = 13.sp,
        )
    }
}
