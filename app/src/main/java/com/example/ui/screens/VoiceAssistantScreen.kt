package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ChatMessage
import com.example.data.UiState
import com.example.data.VoiceAssistantState
import com.example.services.LuzzVoiceForegroundService
import com.example.ui.components.CentralMicButton
import com.example.ui.components.GlassCard
import com.example.ui.components.LuzzScreenHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.LuzzViewModel

@Composable
fun VoiceAssistantScreen(
    viewModel: LuzzViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val partialText by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val localPrefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isVoiceServiceRunning.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()

    val lastAssistantMsg: ChatMessage? = (messagesState as? UiState.Success)?.data
        ?.lastOrNull { it.role == "assistant" }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.toggleMicListening()
    }

    val servicePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val micOk = perms[Manifest.permission.RECORD_AUDIO] == true || viewModel.deviceOperator.hasMicPermission()
        if (micOk) {
            LuzzVoiceForegroundService.start(context)
            viewModel.setWakeEnabled(true)
        }
    }

    val previewBanner = if (LocalInspectionMode.current) painterResource(R.drawable.img_voice_banner) else null

    val stateColor = when (voiceState) {
        VoiceAssistantState.LISTENING -> ElectricCyan
        VoiceAssistantState.THINKING -> RoyalViolet
        VoiceAssistantState.SPEAKING -> EmeraldOnline
        VoiceAssistantState.IDLE -> TextSecondary
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, MidnightBg, ObsidianVoid)))
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LuzzScreenHeader(
            title = "Asisten Suara",
            subtitle = "Bahasa Indonesia • SpeechRecognizer & TTS",
            onBack = onBack,
            trailing = {
                StatusBadge(label = voiceState.labelId, dotColor = stateColor)
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(120.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, stateColor.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
        ) {
            AsyncImage(
                model = R.drawable.img_voice_banner,
                contentDescription = stringResource(R.string.cd_voice_banner),
                placeholder = previewBanner,
                error = previewBanner,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        VoiceWaveformVisualizer(
            voiceState = voiceState,
            rmsLevel = rmsLevel,
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        CentralMicButton(
            voiceState = voiceState,
            buttonSize = 112.dp,
            onClick = {
                if (viewModel.deviceOperator.hasMicPermission()) {
                    viewModel.toggleMicListening()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = when {
                voiceError != null -> voiceError.orEmpty()
                partialText.isNotBlank() -> "\"$partialText\""
                else -> "Ketuk mikrofon lalu ucapkan perintah Anda.\nContoh: \"Hai LUZZ, buka WhatsApp\""
            },
            style = MaterialTheme.typography.bodyLarge,
            color = if (voiceError != null) CoralAlert else TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.voiceManager.stopSpeaking() },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("voice_interrupt_button")
            ) {
                Icon(Icons.Filled.VolumeOff, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Interupsi TTS")
            }
            Button(
                onClick = { viewModel.cancelOngoingAi() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = CoralAlert.copy(alpha = 0.2f),
                    contentColor = CoralAlert
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("voice_stop_all_button")
            ) {
                Icon(Icons.Filled.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Hentikan")
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Last AI Spoken Answer
        GlassCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "Balasan Terakhir LUZZ",
                style = MaterialTheme.typography.labelLarge,
                color = ElectricCyan
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = lastAssistantMsg?.text ?: "Belum ada balasan suara. Silakan mulai berbicara.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Continuous conversation & Foreground Service Controls
        GlassCard(modifier = Modifier.padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Percakapan Berkelanjutan", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("Otomatis mendengarkan lagi setelah TTS selesai", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Switch(
                    checked = localPrefs.continuousVoice,
                    onCheckedChange = { viewModel.setContinuousVoice(it) },
                    modifier = Modifier.testTag("voice_continuous_switch")
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Layanan Latar Depan \"Hai LUZZ\"", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        if (isServiceRunning) "Layanan mikrofon aktif di notifikasi"
                        else "Jalankan sesi siap-dengar transparan",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isServiceRunning) EmeraldOnline else TextSecondary
                    )
                }
                Switch(
                    checked = isServiceRunning,
                    onCheckedChange = { enable ->
                        if (enable) {
                            val req = mutableListOf(Manifest.permission.RECORD_AUDIO)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                req.add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            if (viewModel.deviceOperator.hasMicPermission() && viewModel.deviceOperator.hasNotificationPermission()) {
                                LuzzVoiceForegroundService.start(context)
                                viewModel.setWakeEnabled(true)
                            } else {
                                servicePermissionLauncher.launch(req.toTypedArray())
                            }
                        } else {
                            LuzzVoiceForegroundService.stop(context)
                            viewModel.setWakeEnabled(false)
                        }
                    },
                    modifier = Modifier.testTag("voice_foreground_service_switch")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GoldAmber.copy(alpha = 0.1f))
                    .padding(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = GoldAmber,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Keterbatasan Android: deteksi hotword always-on di layar terkunci dibatasi oleh OS (hanya aplikasi sistem/privileged). Alternatif resmi yang dipakai LUZZ AI adalah tombol mikrofon langsung dan Layanan Latar Depan transparan yang dapat Anda hentikan kapan saja.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GoldAmber
                )
            }
        }
    }
}
