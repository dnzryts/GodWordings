package com.biblewordings.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Stage-1 placeholder: proves the shared UI runs on both Android and iPhone. */
@Composable
fun SharedApp() {
    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF1B6FA8))) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF2E86C1)).padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("✝", color = Color(0xFFFFD54F), fontSize = 56.sp)
            Spacer(Modifier.height(12.dp))
            Text("Bible Wordings", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("வேத வசனங்கள்", color = Color(0xFFFFD54F), fontSize = 18.sp)
            Spacer(Modifier.height(24.dp))
            Text(
                "“The LORD is my shepherd; I shall not want.”\n— Psalm 23:1",
                color = Color.White, textAlign = TextAlign.Center, fontSize = 18.sp,
            )
            Spacer(Modifier.height(24.dp))
            Text("Shared code running on " + platformName(), color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
        }
    }
}
