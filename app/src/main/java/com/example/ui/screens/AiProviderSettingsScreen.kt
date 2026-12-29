package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.GlassCard
import com.example.ui.components.LuzzScreenHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.LuzzViewModel

private data class ModelOption(
    val id: String,
    val title: String,
    val description: String,
    val tag: String
)

private val modelOptions = listOf(
    ModelOption(
        id = "gemini-4-hydrogen",
        title = "Gemini 4 Hydrogen (Rekomendasi)",
        description = "Cepat, cerdas untuk percakapan Indonesia, perencanaan agen, dan analisis vision MT5. Dilengkapi fallback otomatis.",
        tag = "DEFAULT"
    ),
    ModelOption(
        id = "gemini-3.5-flash-lite",
        title = "Gemini 3.5 Flash-Lite",
        description = "Ultra-ringan dan sangat responsif untuk perintah suara harian serta penghematan kuota.",
        tag = "CEPAT"
    ),
    ModelOption(
        id = "gemini-3.8-flash",
        title = "Gemini 3.8 Flash",
        description = "Alternatif serba guna untuk penalaran konteks lebih panjang.",
        tag = "PRO"
    )
)

@Composable
fun AiProviderSettingsScreen(
    viewModel: LuzzViewModel,
    onBack: () -> Unit
) {
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, MidnightBg, ObsidianVoid)))
    ) {
        LuzzScreenHeader(
            title = "Pengaturan Penyedia AI",
            subtitle = "Firebase AI Logic • Tanpa API key di perangkat",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(borderColor = EmeraldOnline.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Firebase AI Logic (Gemini)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        StatusBadge(label = "Terhubung", dotColor = EmeraldOnline)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "LUZZ AI terhubung langsung melalui Firebase AI Logic dengan pengamanan App Check. Tidak ada kunci API privat yang ditanam atau berisiko bocor di dalam APK.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            item {
                Text("Pilih Model Utama", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }

            modelOptions.forEach { option ->
                item(key = option.id) {
                    val selected = prefs.preferredModel == option.id
                    GlassCard(
                        borderColor = if (selected) ElectricCyan else MaterialTheme.colorScheme.outline,
                        onClick = { viewModel.setPreferredModel(option.id) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = option.title,
                                tint = if (selected) ElectricCyan else TextMuted
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(option.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(option.id, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            }
                            StatusBadge(label = option.tag, dotColor = if (selected) ElectricCyan else RoyalViolet)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(option.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            item {
                GlassCard {
                    Text("Penanganan Kuota & Fallback", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Saat model utama mengalami batas kecepatan (429), padat (503), atau timeout, LUZZ AI otomatis beralih ke gemini-3.5-flash-lite. Jika kuota tetap penuh, pesan error yang jelas akan ditampilkan tanpa jawaban palsu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
