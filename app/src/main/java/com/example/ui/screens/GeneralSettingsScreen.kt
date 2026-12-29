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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.auth.signOutGoogle
import com.example.ui.components.GlassCard
import com.example.ui.components.LuzzScreenHeader
import com.example.ui.navigation.ROUTE_ABOUT
import com.example.ui.navigation.ROUTE_AI_PROVIDER
import com.example.ui.navigation.ROUTE_PERMISSIONS
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.LuzzViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun GeneralSettingsScreen(
    viewModel: LuzzViewModel,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val user = Firebase.auth.currentUser

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, MidnightBg, ObsidianVoid)))
    ) {
        LuzzScreenHeader(
            title = "Pengaturan Umum",
            subtitle = "Suara, keamanan & akun Anda",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard {
                    Text("Akun Google Terhubung", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(user?.displayName ?: "Pengguna LUZZ", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    if (!user?.email.isNullOrBlank()) {
                        Text(user?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            item {
                GlassCard {
                    Text("Suara & Text-to-Speech", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Balasan Suara (TTS)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("Bacakan jawaban AI dalam Bahasa Indonesia", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = prefs.ttsEnabled,
                            onCheckedChange = { viewModel.setTtsEnabled(it) }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Kecepatan Bicara: ${"%.1f".format(prefs.ttsSpeechRate)}x",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Slider(
                        value = prefs.ttsSpeechRate,
                        onValueChange = { viewModel.setTtsRate(it) },
                        valueRange = 0.6f..1.8f
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Konfirmasi Aksi Sensitif", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("Selalu minta persetujuan sebelum kirim pesan", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Switch(
                            checked = prefs.requireConfirmation,
                            onCheckedChange = { viewModel.setRequireConfirmation(it) }
                        )
                    }
                }
            }

            item {
                SettingsLinkCard("Penyedia & Model AI", prefs.preferredModel, Icons.Filled.Psychology) {
                    onNavigate(ROUTE_AI_PROVIDER)
                }
            }
            item {
                SettingsLinkCard("Dasbor Izin & Keamanan", "Mikrofon, Aksesibilitas, Notifikasi", Icons.Filled.Shield) {
                    onNavigate(ROUTE_PERMISSIONS)
                }
            }
            item {
                SettingsLinkCard("Tentang LUZZ AI", "Versi 1.0 • com.luzz.ai", Icons.Filled.Info) {
                    onNavigate(ROUTE_ABOUT)
                }
            }

            item {
                Button(
                    onClick = {
                        signOutGoogle(credentialManager, scope)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralAlert.copy(alpha = 0.2f),
                        contentColor = CoralAlert
                    ),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("settings_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Keluar dari Akun Google")
                }
            }
        }
    }
}

@Composable
private fun SettingsLinkCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    GlassCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextSecondary)
        }
    }
}
