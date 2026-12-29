package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.GlassCard
import com.example.ui.components.LuzzScreenHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.LuzzViewModel

@Composable
fun PermissionsDashboardScreen(
    viewModel: LuzzViewModel,
    onBack: () -> Unit
) {
    var refreshTick by remember { mutableIntStateOf(0) }
    val isA11yOn by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val isNotifListenerOn by viewModel.isNotificationListenerConnected.collectAsStateWithLifecycle()

    val micGranted = remember(refreshTick) { viewModel.deviceOperator.hasMicPermission() }
    val notifGranted = remember(refreshTick) { viewModel.deviceOperator.hasNotificationPermission() }
    val a11yGranted = isA11yOn || remember(refreshTick) { viewModel.deviceOperator.isAccessibilityEnabled() }
    val waNotifGranted = isNotifListenerOn || remember(refreshTick) { viewModel.deviceOperator.isNotificationListenerEnabled() }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshTick++
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshTick++
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, MidnightBg, ObsidianVoid)))
    ) {
        LuzzScreenHeader(
            title = "Dasbor Izin & Keamanan",
            subtitle = "Izin hanya diminta saat fitur dipakai",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PermissionCard(
                    title = "Mikrofon (Suara)",
                    description = "Diperlukan untuk pengenalan suara Bahasa Indonesia dan sesi asisten suara.",
                    granted = micGranted,
                    actionLabel = if (micGranted) "Kelola di Info Aplikasi" else "Izinkan Mikrofon",
                    onAction = {
                        if (micGranted) viewModel.deviceOperator.openAppDetailsSettings()
                        else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                )
            }
            item {
                PermissionCard(
                    title = "Notifikasi Sistem",
                    description = "Menampilkan indikator transparan saat Layanan Latar Depan suara aktif.",
                    granted = notifGranted,
                    actionLabel = if (notifGranted) "Kelola di Info Aplikasi" else "Izinkan Notifikasi",
                    onAction = {
                        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.deviceOperator.openAppDetailsSettings()
                        }
                    }
                )
            }
            item {
                PermissionCard(
                    title = "Layanan Aksesibilitas",
                    description = "Opsional untuk operator perangkat: Home, Kembali, Recents, Scroll, baca layar, dan ketuk elemen.",
                    granted = a11yGranted,
                    actionLabel = if (a11yGranted) "Kelola Aksesibilitas" else "Aktifkan Aksesibilitas",
                    onAction = {
                        viewModel.runOperatorAction("Aksesibilitas") {
                            viewModel.deviceOperator.openAccessibilitySettings()
                        }
                    }
                )
            }
            item {
                PermissionCard(
                    title = "Akses Notifikasi (WhatsApp)",
                    description = "Opsional untuk membaca notifikasi WhatsApp masuk dan menyiapkan balasan langsung setelah konfirmasi Anda.",
                    granted = waNotifGranted,
                    actionLabel = if (waNotifGranted) "Kelola Akses Notifikasi" else "Aktifkan Akses Notifikasi",
                    onAction = {
                        viewModel.runOperatorAction("Notifikasi") {
                            viewModel.deviceOperator.openNotificationListenerSettings()
                        }
                    }
                )
            }
            item {
                GlassCard(borderColor = GoldAmber.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Gambar Chart MT5 (Photo Picker)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        StatusBadge(label = "Tanpa Izin", dotColor = EmeraldOnline)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "LUZZ AI memakai Android Photo Picker resmi sehingga Anda tidak perlu memberikan izin akses seluruh galeri.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Internet & Keamanan Cloud", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        StatusBadge(label = "Aktif", dotColor = EmeraldOnline)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tindakan sensitif seperti mengirim balasan WhatsApp selalu membutuhkan konfirmasi eksplisit Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { refreshTick++ },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Perbarui Status Izin")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    GlassCard(borderColor = if (granted) EmeraldOnline.copy(alpha = 0.4f) else CoralAlert.copy(alpha = 0.4f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
            StatusBadge(
                label = if (granted) "Aktif" else "Nonaktif",
                dotColor = if (granted) EmeraldOnline else CoralAlert
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (granted) MaterialTheme.colorScheme.surfaceVariant else ElectricCyan,
                contentColor = if (granted) TextPrimary else ObsidianVoid
            ),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(actionLabel)
        }
    }
}
