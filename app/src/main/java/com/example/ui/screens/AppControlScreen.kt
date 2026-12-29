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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecentActors
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.GlassCard
import com.example.ui.components.LuzzScreenHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.LuzzViewModel

@Composable
fun AppControlScreen(
    viewModel: LuzzViewModel,
    onBack: () -> Unit
) {
    val isA11yOn by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val screenText by viewModel.accessibilityScreenText.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var webQuery by remember { mutableStateOf("") }
    var tapTarget by remember { mutableStateOf("") }
    var typeInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.refreshInstalledApps()
    }

    val filteredApps = remember(installedApps, searchQuery) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.appName.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianVoid, MidnightBg, ObsidianVoid)))
    ) {
        LuzzScreenHeader(
            title = "Kontrol Perangkat",
            subtitle = "Operator Android & Aksesibilitas",
            onBack = onBack,
            trailing = {
                StatusBadge(
                    label = if (isA11yOn) "A11y Aktif" else "A11y Nonaktif",
                    dotColor = if (isA11yOn) EmeraldOnline else CoralAlert
                )
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isA11yOn) {
                item {
                    GlassCard(borderColor = CoralAlert.copy(alpha = 0.5f)) {
                        Text(
                            text = "Layanan Aksesibilitas Belum Aktif",
                            style = MaterialTheme.typography.titleSmall,
                            color = CoralAlert
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Anda tetap bisa membuka aplikasi, YouTube, Google, dan situs web. Aktifkan Aksesibilitas LUZZ AI untuk aksi Home/Back/Scroll/Baca Layar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { viewModel.runOperatorAction("Aksesibilitas") { viewModel.deviceOperator.openAccessibilitySettings() } },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianVoid),
                            modifier = Modifier.height(48.dp).testTag("open_accessibility_settings_button")
                        ) {
                            Text("Buka Pengaturan Aksesibilitas")
                        }
                    }
                }
            }

            // Global Navigation Buttons
            item {
                GlassCard {
                    Text("Aksi Navigasi Sistem", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.runOperatorAction("Home") { viewModel.deviceOperator.performGlobalHome() } },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("op_home_button")
                        ) {
                            Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Home")
                        }
                        OutlinedButton(
                            onClick = { viewModel.runOperatorAction("Kembali") { viewModel.deviceOperator.performGlobalBack() } },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("op_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Back")
                        }
                        OutlinedButton(
                            onClick = { viewModel.runOperatorAction("Recents") { viewModel.deviceOperator.performGlobalRecents() } },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("op_recents_button")
                        ) {
                            Icon(Icons.Filled.RecentActors, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Apps")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.runOperatorAction("Gulir Atas") { viewModel.deviceOperator.performScroll(down = false) } },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Gulir Atas")
                        }
                        OutlinedButton(
                            onClick = { viewModel.runOperatorAction("Gulir Bawah") { viewModel.deviceOperator.performScroll(down = true) } },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Gulir Bawah")
                        }
                    }
                }
            }

            // Quick Web / YouTube / Google launcher
            item {
                GlassCard {
                    Text("Cari Google, YouTube & Web", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = webQuery,
                        onValueChange = { webQuery = it },
                        placeholder = { Text("Ketik kata kunci atau URL (mis. google.com)", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = GlassStroke,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("op_web_query_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (webQuery.isNotBlank()) viewModel.runOperatorAction("Google") { viewModel.deviceOperator.searchGoogle(webQuery) } },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianVoid),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("op_search_google_button")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Google")
                        }
                        OutlinedButton(
                            onClick = { if (webQuery.isNotBlank()) viewModel.runOperatorAction("YouTube") { viewModel.deviceOperator.searchYouTube(webQuery) } },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("op_search_youtube_button")
                        ) {
                            Text("YouTube")
                        }
                        OutlinedButton(
                            onClick = { if (webQuery.isNotBlank()) viewModel.runOperatorAction("Web") { viewModel.deviceOperator.launchUrl(webQuery) } },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("op_open_url_button")
                        ) {
                            Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("URL")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { viewModel.runOperatorAction("WhatsApp") { viewModel.deviceOperator.launchWhatsApp() } }) {
                            Text("Buka WhatsApp", color = EmeraldOnline)
                        }
                        TextButton(onClick = { viewModel.runOperatorAction("MT5") { viewModel.deviceOperator.launchMt5() } }) {
                            Text("Buka MT5", color = ElectricCyan)
                        }
                        TextButton(onClick = { viewModel.runOperatorAction("Settings") { viewModel.deviceOperator.openAndroidSettings() } }) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(14.dp), tint = TextSecondary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Setelan HP", color = TextSecondary)
                        }
                    }
                }
            }

            // Accessibility Reader / Tap / Type Tester
            item {
                GlassCard {
                    Text("Aksesibilitas Layar (Baca / Ketuk / Ketik)", style = MaterialTheme.typography.titleSmall, color = RoyalViolet)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tapTarget,
                            onValueChange = { tapTarget = it },
                            placeholder = { Text("Teks tombol untuk diketuk", color = TextMuted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { if (tapTarget.isNotBlank()) viewModel.runOperatorAction("Ketuk") { viewModel.deviceOperator.tapText(tapTarget) } },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Ketuk") }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = typeInput,
                            onValueChange = { typeInput = it },
                            placeholder = { Text("Teks untuk diketik", color = TextMuted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { if (typeInput.isNotBlank()) viewModel.runOperatorAction("Ketik") { viewModel.deviceOperator.typeText(typeInput) } },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Ketik") }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.runOperatorAction("Baca Layar") { viewModel.deviceOperator.readScreenText() } },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("op_read_screen_button")
                    ) {
                        Text("Baca Teks Layar Aktif")
                    }
                    if (screenText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = screenText.take(600),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Installed Applications
            item {
                Text("Aplikasi Terinstal (${filteredApps.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari aplikasi...", color = TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("op_app_search_input")
                )
            }

            items(filteredApps.take(40), key = { it.packageName }) { app ->
                GlassCard(
                    contentPadding = 12.dp,
                    onClick = {
                        viewModel.runOperatorAction(app.appName) {
                            viewModel.deviceOperator.launchAppByPackage(app.packageName)
                        }
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Buka ${app.appName}", tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
