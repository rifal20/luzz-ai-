package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.GlassCard
import com.example.ui.components.LuzzScreenHeader
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AboutScreen(
    onBack: () -> Unit
) {
    val previewLogo = if (LocalInspectionMode.current) painterResource(R.drawable.img_luzz_core) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, MidnightBg, ObsidianVoid)))
    ) {
        LuzzScreenHeader(
            title = "Tentang LUZZ AI",
            subtitle = "Versi 1.0.0 • com.luzz.ai",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .border(2.dp, Brush.sweepGradient(listOf(ElectricCyan, RoyalViolet, ElectricCyan)), CircleShape)
                ) {
                    AsyncImage(
                        model = R.drawable.img_luzz_core,
                        contentDescription = stringResource(R.string.cd_luzz_logo),
                        placeholder = previewLogo,
                        error = previewLogo,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("LUZZ AI", style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                Text("Paket: com.luzz.ai • Versi 1.0 (build 1)", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
            }

            item {
                GlassCard {
                    Text("Arsitektur Teknis", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Native Android: Kotlin, Jetpack Compose & Material 3\n" +
                            "• Otak AI: Firebase AI Logic (Gemini 4 Hydrogen & 3.5 Flash-Lite)\n" +
                            "• Sinkronisasi: Firebase Firestore & Google Sign-In\n" +
                            "• Suara: Android SpeechRecognizer (id-ID) & Text-to-Speech\n" +
                            "• Operator: AccessibilityService & Android Intents\n" +
                            "• WhatsApp: NotificationListenerService + Inline Reply terkonfirmasi\n" +
                            "• MT5: Android Photo Picker + Gemini Vision",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            item {
                GlassCard {
                    Text("Komitmen Keamanan & Transparansi", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Tidak menggunakan API WhatsApp tidak resmi.\n" +
                            "• Tidak pernah membuka, mengubah, atau menutup posisi trading MT5.\n" +
                            "• Tidak meminta kredensial broker atau menyimpan API key di kode.\n" +
                            "• Izin sensitif selalu dapat dinonaktifkan dari Pengaturan Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
