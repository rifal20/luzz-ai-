package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AgentTaskRecord
import com.example.data.ChatMessage
import com.example.data.UiState
import com.example.data.VoiceAssistantState
import com.example.ui.components.CentralMicButton
import com.example.ui.components.GlassCard
import com.example.ui.components.QuickActionTile
import com.example.ui.components.StatusBadge
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.navigation.ROUTE_AI_PROVIDER
import com.example.ui.navigation.ROUTE_CHAT
import com.example.ui.navigation.ROUTE_CONTROL
import com.example.ui.navigation.ROUTE_MT5
import com.example.ui.navigation.ROUTE_PERMISSIONS
import com.example.ui.navigation.ROUTE_SETTINGS
import com.example.ui.navigation.ROUTE_TASKS
import com.example.ui.navigation.ROUTE_VOICE
import com.example.ui.navigation.ROUTE_WHATSAPP
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WhatsappGreen
import com.example.viewmodel.LuzzViewModel

@Composable
fun DashboardScreen(
    viewModel: LuzzViewModel,
    onNavigate: (String) -> Unit
) {
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val waItems by viewModel.whatsappNotifications.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val isA11yOn by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val isNotifOn by viewModel.isNotificationListenerConnected.collectAsStateWithLifecycle()

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.toggleMicListening()
    }

    val lastMessage: ChatMessage? = (messagesState as? UiState.Success)?.data?.lastOrNull()
    val recentTasks: List<AgentTaskRecord> = (tasksState as? UiState.Success)?.data.orEmpty().take(3)
    val previewLogo = if (LocalInspectionMode.current) painterResource(R.drawable.img_luzz_core) else null

    val voiceStatusColor = when (voiceState) {
        VoiceAssistantState.LISTENING -> ElectricCyan
        VoiceAssistantState.THINKING -> RoyalViolet
        VoiceAssistantState.SPEAKING -> EmeraldOnline
        VoiceAssistantState.IDLE -> TextSecondary
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, MidnightBg, ObsidianVoid))),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header with LUZZ AI logo & status
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, ElectricCyan.copy(alpha = 0.7f), CircleShape)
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
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LUZZ AI",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = localPrefs.preferredModel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusBadge(label = "AI Online", dotColor = EmeraldOnline)
                IconButton(
                    onClick = { onNavigate(ROUTE_SETTINGS) },
                    modifier = Modifier.testTag("dashboard_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.cd_settings_button),
                        tint = TextPrimary
                    )
                }
            }
        }

        // Hero Voice Core Panel
        item {
            GlassCard(
                borderColor = voiceStatusColor.copy(alpha = 0.45f),
                contentPadding = 20.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        label = voiceState.labelId,
                        dotColor = voiceStatusColor
                    )
                    TextButton(
                        onClick = { onNavigate(ROUTE_VOICE) },
                        modifier = Modifier.testTag("open_full_voice_button")
                    ) {
                        Text("Mode Penuh", color = ElectricCyan)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                VoiceWaveformVisualizer(
                    voiceState = voiceState,
                    rmsLevel = rmsLevel
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CentralMicButton(
                        voiceState = voiceState,
                        onClick = {
                            if (viewModel.deviceOperator.hasMicPermission()) {
                                viewModel.toggleMicListening()
                            } else {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when {
                        partialTranscript.isNotBlank() && voiceState == VoiceAssistantState.LISTENING ->
                            "\"$partialTranscript\""
                        voiceState == VoiceAssistantState.IDLE ->
                            "Ketuk mikrofon atau ucapkan \"Hai LUZZ\" di Mode Suara"
                        else -> voiceState.labelId
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                if (voiceState == VoiceAssistantState.SPEAKING || voiceState == VoiceAssistantState.THINKING) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { viewModel.cancelOngoingAi() },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("dashboard_stop_ai_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.StopCircle,
                            contentDescription = stringResource(R.string.cd_stop_speaking),
                            tint = CoralAlert,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Hentikan", color = CoralAlert)
                    }
                }
            }
        }

        // Conversation Preview
        item {
            GlassCard(
                onClick = { onNavigate(ROUTE_CHAT) },
                modifier = Modifier.testTag("dashboard_chat_preview_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pratinjau Percakapan",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "Buka Chat",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = lastMessage?.text ?: "Belum ada percakapan. Ketuk untuk mulai mengobrol dengan LUZZ AI dalam Bahasa Indonesia.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Quick Actions Grid
        item {
            Text(
                text = "Aksi Cepat",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionTile(
                    title = "Kontrol HP",
                    subtitle = if (isA11yOn) "Aksesibilitas aktif" else "Buka aplikasi",
                    icon = Icons.Filled.Apps,
                    accent = ElectricCyan,
                    onClick = { onNavigate(ROUTE_CONTROL) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_control_tile"
                )
                QuickActionTile(
                    title = "WhatsApp",
                    subtitle = if (isNotifOn) "${waItems.size} notif aktif" else "Perlu izin notif",
                    icon = Icons.Filled.MarkChatUnread,
                    accent = WhatsappGreen,
                    onClick = { onNavigate(ROUTE_WHATSAPP) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_whatsapp_tile"
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionTile(
                    title = "Analisis MT5",
                    subtitle = "XAUUSD & Vision AI",
                    icon = Icons.Filled.CandlestickChart,
                    accent = GoldAmber,
                    onClick = { onNavigate(ROUTE_MT5) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_mt5_tile"
                )
                QuickActionTile(
                    title = "Tugas Agen",
                    subtitle = "Otomasi bertahap",
                    icon = Icons.Filled.AccountTree,
                    accent = RoyalViolet,
                    onClick = { onNavigate(ROUTE_TASKS) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_tasks_tile"
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickActionTile(
                    title = "Izin & Keamanan",
                    subtitle = "Kelola akses HP",
                    icon = Icons.Filled.Shield,
                    accent = EmeraldOnline,
                    onClick = { onNavigate(ROUTE_PERMISSIONS) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_permissions_tile"
                )
                QuickActionTile(
                    title = "Penyedia AI",
                    subtitle = "Model & status",
                    icon = Icons.Filled.Settings,
                    accent = ElectricCyan,
                    onClick = { onNavigate(ROUTE_AI_PROVIDER) },
                    modifier = Modifier.weight(1f),
                    testTag = "quick_ai_provider_tile"
                )
            }
        }

        // Recent Activity
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Aktivitas Terbaru",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                TextButton(onClick = { onNavigate(ROUTE_TASKS) }) {
                    Text("Lihat Semua", color = ElectricCyan)
                }
            }
            if (recentTasks.isEmpty()) {
                GlassCard(containerColor = NavySurfaceElevated.copy(alpha = 0.55f)) {
                    Text(
                        text = "Belum ada riwayat tugas agen. Coba katakan: \"Buka YouTube dan cari lagu santai\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    recentTasks.forEach { task ->
                        GlassCard(
                            contentPadding = 14.dp,
                            onClick = { onNavigate(ROUTE_TASKS) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                StatusBadge(
                                    label = task.status,
                                    dotColor = when (task.status) {
                                        "COMPLETED" -> EmeraldOnline
                                        "FAILED", "CANCELLED" -> CoralAlert
                                        else -> ElectricCyan
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = task.summary.ifBlank { task.prompt },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
