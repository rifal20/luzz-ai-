package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Mt5AnalysisRecord
import com.example.data.UiState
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
import com.example.viewmodel.LuzzViewModel

private val TIMEFRAMES = listOf("M1", "M5", "M15", "M30", "H1", "H4", "D1")

@Composable
fun Mt5AssistantScreen(
    viewModel: LuzzViewModel,
    onBack: () -> Unit
) {
    val isBusy by viewModel.mt5Busy.collectAsStateWithLifecycle()
    val mt5Error by viewModel.mt5Error.collectAsStateWithLifecycle()
    val latestAnalysis by viewModel.latestMt5Analysis.collectAsStateWithLifecycle()
    val historyState by viewModel.mt5AnalysesState.collectAsStateWithLifecycle()

    var symbol by remember { mutableStateOf("XAUUSD") }
    var selectedTimeframe by remember { mutableStateOf("M5") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            viewModel.clearMt5Error()
        }
    }

    val previewHero = if (LocalInspectionMode.current) painterResource(R.drawable.img_mt5_hero) else null
    val historyList = (historyState as? UiState.Success)?.data.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, MidnightBg, ObsidianVoid)))
    ) {
        LuzzScreenHeader(
            title = "Asisten Chart MT5",
            subtitle = "Analisis teknikal visual XAUUSD berbasis AI",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { viewModel.runOperatorAction("MT5") { viewModel.deviceOperator.launchMt5() } },
                    modifier = Modifier.testTag("mt5_open_app_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Buka MetaTrader 5",
                        tint = GoldAmber
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, GoldAmber.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                ) {
                    AsyncImage(
                        model = selectedImageUri ?: R.drawable.img_mt5_hero,
                        contentDescription = stringResource(R.string.cd_mt5_banner),
                        placeholder = previewHero,
                        error = previewHero,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Financial Safety Notice
            item {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CoralAlert.copy(alpha = 0.12f))
                        .border(1.dp, CoralAlert.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "KESELAMATAN FINANSIAL: LUZZ AI adalah asisten analisis edukatif, BUKAN bot trading otomatis. Tidak membuka/mengubah/menutup posisi, tidak meminta kredensial MT5, dan tidak menjamin profit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralAlert
                    )
                }
            }

            // Controls Card
            item {
                GlassCard(borderColor = GoldAmber.copy(alpha = 0.4f)) {
                    OutlinedTextField(
                        value = symbol,
                        onValueChange = { symbol = it.uppercase().take(20) },
                        label = { Text("Simbol Instrumen") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("mt5_symbol_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Timeframe", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TIMEFRAMES.forEach { tf ->
                            FilterChip(
                                selected = selectedTimeframe == tf,
                                onClick = { selectedTimeframe = tf },
                                label = { Text(tf) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("mt5_pick_screenshot_button")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (selectedImageUri == null) "Pilih Chart" else "Ganti Chart")
                        }
                        Button(
                            onClick = {
                                val uri = selectedImageUri
                                if (uri != null) {
                                    viewModel.analyzeMt5Image(uri, symbol, selectedTimeframe)
                                }
                            },
                            enabled = selectedImageUri != null && !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAmber, contentColor = ObsidianVoid),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("mt5_analyze_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ObsidianVoid, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Analisis AI")
                            }
                        }
                    }
                    if (mt5Error != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(mt5Error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CoralAlert)
                    }
                }
            }

            if (latestAnalysis != null) {
                item {
                    Text("Hasil Analisis Terbaru", style = MaterialTheme.typography.titleMedium, color = GoldAmber)
                    Spacer(modifier = Modifier.height(8.dp))
                    Mt5AnalysisCard(record = latestAnalysis!!, onDelete = null)
                }
            }

            item {
                Text("Riwayat Analisis Tersimpan (${historyList.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }

            if (historyList.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "Ambil screenshot chart MT5 Anda (mis. XAUUSD M5), lalu pilih melalui tombol \"Pilih Chart\" untuk memulai analisis visual Gemini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(historyList, key = { it.id.ifBlank { it.hashCode().toString() } }) { record ->
                    Mt5AnalysisCard(
                        record = record,
                        onDelete = { if (record.id.isNotBlank()) viewModel.deleteMt5Analysis(record.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun Mt5AnalysisCard(
    record: Mt5AnalysisRecord,
    onDelete: (() -> Unit)?
) {
    GlassCard(borderColor = GoldAmber.copy(alpha = 0.35f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${record.symbol} • ${record.timeframe}", style = MaterialTheme.typography.titleMedium, color = GoldAmber)
                Text("Tren: ${record.trend}", style = MaterialTheme.typography.bodySmall, color = EmeraldOnline)
            }
            StatusBadge(label = record.confidence, dotColor = ElectricCyan)
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus analisis", tint = TextMuted)
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        AnalysisField("Struktur Pasar", record.marketStructure)
        AnalysisField("Support", record.supportLevels)
        AnalysisField("Resistance", record.resistanceLevels)
        AnalysisField("Supply & Demand", record.supplyDemandZones)
        AnalysisField("Likuiditas / Breakout", record.liquidityNotes)
        AnalysisField("Potensi Entry", record.entryZone)
        AnalysisField("Referensi SL", record.stopLossZone)
        AnalysisField("Referensi TP", record.takeProfitZone)
        AnalysisField("Invalidasi & Risiko", record.invalidation)
        Spacer(modifier = Modifier.height(6.dp))
        Text(record.disclaimer, style = MaterialTheme.typography.bodySmall, color = TextMuted)
    }
}

@Composable
private fun AnalysisField(label: String, value: String) {
    if (value.isBlank()) return
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
        Text(value, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
    }
}
