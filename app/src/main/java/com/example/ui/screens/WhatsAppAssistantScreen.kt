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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.WaNotificationItem
import com.example.ui.components.GlassCard
import com.example.ui.components.LuzzScreenHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WhatsappGreen
import com.example.viewmodel.LuzzViewModel

@Composable
fun WhatsAppAssistantScreen(
    viewModel: LuzzViewModel,
    onBack: () -> Unit
) {
    val isNotifEnabled by viewModel.isNotificationListenerConnected.collectAsStateWithLifecycle()
    val notifications by viewModel.whatsappNotifications.collectAsStateWithLifecycle()
    val draftReply by viewModel.waDraftReply.collectAsStateWithLifecycle()
    val draftBusy by viewModel.waDraftBusy.collectAsStateWithLifecycle()

    var selectedItem by remember(notifications) {
        mutableStateOf(notifications.firstOrNull())
    }
    var userInstruction by remember { mutableStateOf("Balas: nanti aku hubungi lagi.") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, MidnightBg, ObsidianVoid)))
    ) {
        LuzzScreenHeader(
            title = "Asisten WhatsApp",
            subtitle = "Notifikasi resmi Android & balasan terkonfirmasi",
            onBack = onBack,
            trailing = {
                StatusBadge(
                    label = if (isNotifEnabled) "Izin Aktif" else "Perlu Izin",
                    dotColor = if (isNotifEnabled) WhatsappGreen else CoralAlert
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GoldAmber.copy(alpha = 0.1f))
                        .padding(12.dp)
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = GoldAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "LUZZ AI hanya membaca notifikasi WhatsApp resmi setelah Anda memberi izin Akses Notifikasi. Aplikasi tidak menggunakan API WhatsApp tidak resmi dan selalu meminta konfirmasi Anda sebelum mengirim balasan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GoldAmber
                    )
                }
            }

            if (!isNotifEnabled) {
                item {
                    GlassCard(borderColor = WhatsappGreen.copy(alpha = 0.5f)) {
                        Text("Aktifkan Akses Notifikasi", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Berikan izin \"LUZZ AI Asisten Notifikasi\" di pengaturan Android agar pesan WhatsApp yang masuk dapat diringkas dan dibalas dengan aman.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { viewModel.runOperatorAction("Akses Notifikasi") { viewModel.deviceOperator.openNotificationListenerSettings() } },
                                colors = ButtonDefaults.buttonColors(containerColor = WhatsappGreen, contentColor = ObsidianVoid),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("wa_open_notif_settings_button")
                            ) {
                                Text("Buka Izin Notifikasi")
                            }
                            OutlinedButton(
                                onClick = { viewModel.runOperatorAction("WhatsApp") { viewModel.deviceOperator.launchWhatsApp() } },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Buka WA")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Notifikasi WhatsApp Tertangkap (${notifications.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }

            if (notifications.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = if (isNotifEnabled) {
                                "Belum ada notifikasi WhatsApp baru yang aktif saat ini. Saat pesan masuk, pesan akan tampil di sini."
                            } else {
                                "Setelah izin Akses Notifikasi diaktifkan, pesan WhatsApp masuk akan muncul di daftar ini."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = { viewModel.runOperatorAction("WhatsApp") { viewModel.deviceOperator.launchWhatsApp() } }) {
                            Text("Buka WhatsApp Sekarang", color = WhatsappGreen)
                        }
                    }
                }
            } else {
                items(notifications, key = { it.key }) { item ->
                    val isSelected = selectedItem?.key == item.key
                    GlassCard(
                        borderColor = if (isSelected) WhatsappGreen else MaterialTheme.colorScheme.outline,
                        onClick = { selectedItem = item }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.sender, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            StatusBadge(
                                label = if (item.canInlineReply) "Bisa Balas" else "Baca Saja",
                                dotColor = if (item.canInlineReply) EmeraldOnline else TextMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(item.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }

            val current: WaNotificationItem? = selectedItem
            if (current != null) {
                item {
                    GlassCard(borderColor = ElectricCyan.copy(alpha = 0.5f)) {
                        Text("Susun Balasan untuk ${current.sender}", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = userInstruction,
                            onValueChange = { userInstruction = it },
                            label = { Text("Arahan ke LUZZ AI") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.generateWhatsAppDraft(current, userInstruction) },
                            enabled = !draftBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("wa_generate_draft_button")
                        ) {
                            if (draftBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricCyan, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buat Saran Balasan AI")
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = draftReply,
                            onValueChange = { viewModel.updateWaDraft(it) },
                            label = { Text("Teks Balasan (Tinjau sebelum kirim)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("wa_draft_reply_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.confirmAndSendWhatsAppReply(current, draftReply) },
                            enabled = current.canInlineReply && draftReply.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsappGreen, contentColor = ObsidianVoid),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("wa_confirm_send_button")
                        ) {
                            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tinjau & Kirim Balasan")
                        }
                    }
                }
            }
        }
    }
}
