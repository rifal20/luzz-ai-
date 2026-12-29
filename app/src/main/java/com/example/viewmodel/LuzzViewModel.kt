package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocalPrefs
import com.example.core.PrefsStore
import com.example.data.AgentActionType
import com.example.data.AgentStepPlan
import com.example.data.AgentTaskRecord
import com.example.data.ChatMessage
import com.example.data.InstalledAppInfo
import com.example.data.LuzzAiEngine
import com.example.data.LuzzRepository
import com.example.data.Mt5AnalysisRecord
import com.example.data.PendingConfirmation
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VoiceAssistantState
import com.example.data.WaNotificationItem
import com.example.services.DeviceOperator
import com.example.services.LuzzAccessibilityService
import com.example.services.LuzzNotificationListenerService
import com.example.services.LuzzVoiceForegroundService
import com.example.services.VoiceAssistantManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "LuzzViewModel"
private const val STOP_TIMEOUT_MS = 5000L

class LuzzViewModel(
    private val repository: LuzzRepository,
    private val aiEngine: LuzzAiEngine,
    private val prefsStore: PrefsStore,
    val deviceOperator: DeviceOperator,
    appContext: Context,
    val currentUserId: String,
    userDisplayName: String,
    userEmail: String?
) : ViewModel() {

    private val appCtx = appContext.applicationContext

    val voiceManager = VoiceAssistantManager(appCtx) { transcript ->
        handleVoiceTranscript(transcript)
    }

    val voiceState: StateFlow<VoiceAssistantState> = voiceManager.voiceState
    val partialTranscript: StateFlow<String> = voiceManager.partialText
    val rmsLevel: StateFlow<Float> = voiceManager.rmsLevel
    val voiceError: StateFlow<String?> = voiceManager.voiceError

    val isAccessibilityConnected: StateFlow<Boolean> = LuzzAccessibilityService.isConnected
    val isNotificationListenerConnected: StateFlow<Boolean> = LuzzNotificationListenerService.isConnected
    val isVoiceServiceRunning: StateFlow<Boolean> = LuzzVoiceForegroundService.isRunning
    val whatsappNotifications: StateFlow<List<WaNotificationItem>> =
        LuzzNotificationListenerService.whatsappNotifications

    val localPrefs: StateFlow<LocalPrefs> = prefsStore.prefsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = LocalPrefs()
    )

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("profile", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = repository.observeMessages(currentUserId)
        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("messages", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val tasksState: StateFlow<UiState<List<AgentTaskRecord>>> = repository.observeTasks(currentUserId)
        .map<List<AgentTaskRecord>, UiState<List<AgentTaskRecord>>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("tasks", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val mt5AnalysesState: StateFlow<UiState<List<Mt5AnalysisRecord>>> =
        repository.observeMt5Analyses(currentUserId)
            .map<List<Mt5AnalysisRecord>, UiState<List<Mt5AnalysisRecord>>> { UiState.Success(it) }
            .catch { error -> emit(handleFlowError("mt5_analyses", error)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isAiBusy = MutableStateFlow(false)
    val isAiBusy: StateFlow<Boolean> = _isAiBusy.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _accessibilityScreenText = MutableStateFlow("")
    val accessibilityScreenText: StateFlow<String> = _accessibilityScreenText.asStateFlow()

    private val _waDraftReply = MutableStateFlow("")
    val waDraftReply: StateFlow<String> = _waDraftReply.asStateFlow()

    private val _waDraftBusy = MutableStateFlow(false)
    val waDraftBusy: StateFlow<Boolean> = _waDraftBusy.asStateFlow()

    private val _mt5Busy = MutableStateFlow(false)
    val mt5Busy: StateFlow<Boolean> = _mt5Busy.asStateFlow()

    private val _latestMt5Analysis = MutableStateFlow<Mt5AnalysisRecord?>(null)
    val latestMt5Analysis: StateFlow<Mt5AnalysisRecord?> = _latestMt5Analysis.asStateFlow()

    private val _mt5Error = MutableStateFlow<String?>(null)
    val mt5Error: StateFlow<String?> = _mt5Error.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private var activeAiJob: Job? = null
    private var activeTaskJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(userDisplayName, userEmail, onboardingDone = false)
            refreshInstalledApps()
        }
    }

    private fun handleFlowError(source: String, error: Throwable): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing $source", root)
        return UiState.Error(root.localizedMessage ?: "Gagal memuat data $source.")
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun clearAiError() {
        _aiError.value = null
    }

    fun clearMt5Error() {
        _mt5Error.value = null
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    fun requestConfirmation(confirmation: PendingConfirmation) {
        _pendingConfirmation.value = confirmation
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = deviceOperator.getInstalledLaunchableApps()
            _installedApps.value = apps
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            prefsStore.setOnboardingSeen(true)
            repository.updateProfilePreferences(onboardingDone = true)
        }
    }

    fun setPreferredModel(model: String) {
        viewModelScope.launch {
            prefsStore.setPreferredModel(model)
            repository.updateProfilePreferences(preferredModel = model)
            _statusBanner.value = "Model AI aktif diubah ke $model"
        }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setTtsEnabled(enabled)
            repository.updateProfilePreferences(ttsEnabled = enabled)
            if (!enabled) voiceManager.stopSpeaking()
        }
    }

    fun setTtsRate(rate: Float) {
        voiceManager.setSpeechRate(rate)
        viewModelScope.launch {
            prefsStore.setTtsRate(rate)
            repository.updateProfilePreferences(ttsSpeechRate = rate.toDouble())
        }
    }

    fun setContinuousVoice(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setContinuousVoice(enabled) }
    }

    fun setRequireConfirmation(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setRequireConfirmation(enabled) }
    }

    fun setWakeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setWakeEnabled(enabled)
            repository.updateProfilePreferences(wakePhraseEnabled = enabled)
        }
    }

    fun toggleMicListening() {
        when (voiceState.value) {
            VoiceAssistantState.LISTENING -> voiceManager.stopListening()
            VoiceAssistantState.SPEAKING -> {
                voiceManager.stopSpeaking()
                voiceManager.startListening()
            }
            VoiceAssistantState.THINKING -> cancelOngoingAi()
            VoiceAssistantState.IDLE -> {
                if (!deviceOperator.hasMicPermission()) {
                    _statusBanner.value = "Berikan izin mikrofon terlebih dahulu."
                    return
                }
                voiceManager.startListening()
            }
        }
    }

    private fun handleVoiceTranscript(rawTranscript: String) {
        val cleaned = rawTranscript
            .replace(Regex("^(hai|halo|hey)\\s+luzz[,\\s]*", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { rawTranscript }
        sendPrompt(cleaned, channel = "voice", speakResult = true)
    }

    fun cancelOngoingAi() {
        activeAiJob?.cancel()
        activeTaskJob?.cancel()
        _isAiBusy.value = false
        _streamingReply.value = null
        voiceManager.stopSpeaking()
        voiceManager.setIdle()
        _statusBanner.value = "Proses dihentikan."
    }

    fun sendPrompt(prompt: String, channel: String = "chat", speakResult: Boolean = false) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            _aiError.value = null
            _isAiBusy.value = true
            _streamingReply.value = ""
            if (speakResult) voiceManager.setThinking()

            repository.addMessage(role = "user", text = trimmed, channel = channel)

            val history = (messagesState.value as? UiState.Success)?.data.orEmpty()
            val waCount = whatsappNotifications.value.size
            val deviceContext = buildString {
                append("Aksesibilitas aktif: ${isAccessibilityConnected.value}. ")
                append("Akses notifikasi WA aktif: ${isNotificationListenerConnected.value}. ")
                append("Notifikasi WhatsApp belum dibaca: $waCount.")
                if (waCount > 0) {
                    val sample = whatsappNotifications.value.take(3)
                        .joinToString("; ") { "${it.sender}: ${it.message}" }
                    append(" Ringkasan notif: $sample")
                }
            }

            try {
                // Fast check for direct phone-control intent keywords
                val lower = trimmed.lowercase()
                val looksLikeAction = listOf(
                    "buka ", "cari ", "youtube", "whatsapp", "mt5", "metatrader",
                    "kembali ke home", "layar utama", "scroll", "gulir", "pengaturan"
                ).any { it in lower }

                val chosenModel = localPrefs.value.preferredModel
                val (replyText, modelUsed) = if (looksLikeAction) {
                    val (plan, mUsed) = aiEngine.planAgentTask(trimmed)
                    val executedSummary = executeAgentPlanInline(trimmed, plan)
                    val finalReply = if (executedSummary.isNotBlank()) {
                        "${plan.replyIndonesian}\n\n$executedSummary"
                    } else plan.replyIndonesian
                    finalReply to mUsed
                } else {
                    aiEngine.streamChatReply(
                        preferredModel = chosenModel,
                        history = history,
                        userPrompt = trimmed,
                        extraContext = deviceContext
                    ) { partial ->
                        _streamingReply.value = partial
                    }
                }

                _streamingReply.value = null
                val finalAnswer = replyText.ifBlank { "Maaf, saya belum menerima jawaban yang lengkap." }
                repository.addMessage(
                    role = "assistant",
                    text = finalAnswer,
                    channel = channel,
                    modelUsed = modelUsed
                )
                if (speakResult && localPrefs.value.ttsEnabled) {
                    voiceManager.speak(finalAnswer) {
                        if (localPrefs.value.continuousVoice && deviceOperator.hasMicPermission()) {
                            voiceManager.startListening()
                        }
                    }
                } else {
                    voiceManager.setIdle()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI call failed", e)
                val msg = aiEngine.formatFriendlyError(e)
                _aiError.value = msg
                _streamingReply.value = null
                voiceManager.setIdle()
            } finally {
                _isAiBusy.value = false
            }
        }
    }

    fun runAutonomousTask(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        activeTaskJob?.cancel()
        activeTaskJob = viewModelScope.launch {
            _statusBanner.value = "Merencanakan tugas..."
            val taskId = repository.createTask(
                title = "Merencanakan...",
                prompt = trimmed,
                status = "RUNNING",
                steps = listOf("Menganalisis perintah pengguna..."),
                summary = "Sedang menyusun langkah."
            ).getOrNull()

            try {
                val (plan, _) = aiEngine.planAgentTask(trimmed)
                val logs = mutableListOf<String>()
                var failedAny = false

                for (step in plan.steps) {
                    val resultMsg = runSingleStep(step)
                    val ok = resultMsg.isSuccess
                    val line = if (ok) {
                        "✓ ${step.description}: ${resultMsg.getOrNull().orEmpty()}"
                    } else {
                        failedAny = true
                        "✕ ${step.description}: ${resultMsg.exceptionOrNull()?.localizedMessage ?: "Gagal"}"
                    }
                    logs.add(line)
                    if (taskId != null) {
                        repository.updateTask(
                            taskId = taskId,
                            title = plan.title,
                            status = "RUNNING",
                            steps = logs.toList(),
                            summary = "Menjalankan langkah ${logs.size}/${plan.steps.size}..."
                        )
                    }
                    delay(250)
                }

                val finalStatus = if (failedAny && logs.none { it.startsWith("✓") }) "FAILED" else "COMPLETED"
                val finalSummary = if (failedAny) {
                    "Sebagian langkah memerlukan izin atau aplikasi terkait."
                } else {
                    plan.replyIndonesian
                }
                if (taskId != null) {
                    repository.updateTask(
                        taskId = taskId,
                        title = plan.title,
                        status = finalStatus,
                        steps = logs.toList(),
                        summary = finalSummary
                    )
                }
                _statusBanner.value = finalSummary
            } catch (e: CancellationException) {
                if (taskId != null) {
                    repository.updateTask(
                        taskId = taskId,
                        status = "CANCELLED",
                        steps = listOf("Tugas dibatalkan oleh pengguna."),
                        summary = "Dibatalkan."
                    )
                }
                throw e
            } catch (e: Exception) {
                val msg = aiEngine.formatFriendlyError(e)
                if (taskId != null) {
                    repository.updateTask(
                        taskId = taskId,
                        status = "FAILED",
                        steps = listOf("Error: $msg"),
                        summary = msg
                    )
                }
                _aiError.value = msg
            }
        }
    }

    private suspend fun executeAgentPlanInline(
        prompt: String,
        plan: com.example.data.AgentExecutionPlan
    ): String {
        val actionable = plan.steps.filter { it.action != AgentActionType.REPLY_ONLY }
        if (actionable.isEmpty()) return ""
        val logs = mutableListOf<String>()
        for (step in actionable) {
            val res = runSingleStep(step)
            logs.add(
                if (res.isSuccess) "✓ ${res.getOrNull().orEmpty()}"
                else "⚠ ${res.exceptionOrNull()?.localizedMessage ?: "Gagal menjalankan aksi"}"
            )
        }
        repository.createTask(
            title = plan.title,
            prompt = prompt,
            status = if (logs.any { it.startsWith("✓") }) "COMPLETED" else "FAILED",
            steps = logs,
            summary = plan.replyIndonesian
        )
        return logs.joinToString("\n")
    }

    private fun runSingleStep(step: AgentStepPlan): Result<String> {
        return when (step.action) {
            AgentActionType.OPEN_APP -> deviceOperator.launchAppByName(step.target)
            AgentActionType.OPEN_WHATSAPP -> deviceOperator.launchWhatsApp()
            AgentActionType.OPEN_MT5 -> deviceOperator.launchMt5()
            AgentActionType.OPEN_YOUTUBE -> deviceOperator.launchYouTube()
            AgentActionType.SEARCH_YOUTUBE -> deviceOperator.searchYouTube(step.target)
            AgentActionType.SEARCH_GOOGLE -> deviceOperator.searchGoogle(step.target)
            AgentActionType.OPEN_URL -> deviceOperator.launchUrl(step.target)
            AgentActionType.OPEN_SETTINGS -> deviceOperator.openAndroidSettings()
            AgentActionType.GLOBAL_HOME -> deviceOperator.performGlobalHome()
            AgentActionType.GLOBAL_BACK -> deviceOperator.performGlobalBack()
            AgentActionType.GLOBAL_RECENTS -> deviceOperator.performGlobalRecents()
            AgentActionType.SCROLL_DOWN -> deviceOperator.performScroll(down = true)
            AgentActionType.SCROLL_UP -> deviceOperator.performScroll(down = false)
            AgentActionType.READ_SCREEN -> {
                val r = deviceOperator.readScreenText()
                if (r.isSuccess) _accessibilityScreenText.value = r.getOrNull().orEmpty()
                r
            }
            AgentActionType.TAP_TEXT -> deviceOperator.tapText(step.target)
            AgentActionType.TYPE_TEXT -> deviceOperator.typeText(step.target)
            AgentActionType.CHECK_WHATSAPP -> {
                val count = whatsappNotifications.value.size
                Result.success(
                    if (count == 0) "Tidak ada notifikasi WhatsApp baru yang terbaca."
                    else "Ditemukan $count notifikasi WhatsApp terbaru."
                )
            }
            AgentActionType.REPLY_ONLY -> Result.success("Menjawab langsung di percakapan.")
        }
    }

    fun runOperatorAction(label: String, block: () -> Result<String>) {
        val result = block()
        _statusBanner.value = result.getOrElse {
            it.localizedMessage ?: "Gagal menjalankan $label."
        }
        if (label == "Baca Layar" && result.isSuccess) {
            _accessibilityScreenText.value = result.getOrNull().orEmpty()
        }
    }

    fun generateWhatsAppDraft(item: WaNotificationItem, userInstruction: String) {
        viewModelScope.launch {
            _waDraftBusy.value = true
            try {
                val (draft, _) = aiEngine.draftWhatsAppReply(
                    sender = item.sender,
                    message = item.message,
                    userInstruction = userInstruction.ifBlank { "Balas sopan dan singkat" }
                )
                _waDraftReply.value = draft
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusBanner.value = aiEngine.formatFriendlyError(e)
            } finally {
                _waDraftBusy.value = false
            }
        }
    }

    fun updateWaDraft(text: String) {
        _waDraftReply.value = text
    }

    fun confirmAndSendWhatsAppReply(item: WaNotificationItem, replyText: String) {
        if (replyText.isBlank()) {
            _statusBanner.value = "Teks balasan masih kosong."
            return
        }
        requestConfirmation(
            PendingConfirmation(
                title = "Konfirmasi Kirim WhatsApp",
                message = "Kirim balasan ke ${item.sender}:\n\"$replyText\"\n\nLanjutkan?",
                confirmLabel = "Ya, Kirim"
            ) {
                val res = LuzzNotificationListenerService.sendInlineReply(appCtx, item, replyText)
                _statusBanner.value = if (res.isSuccess) {
                    _waDraftReply.value = ""
                    LuzzNotificationListenerService.removeNotificationLocal(item.key)
                    "Balasan berhasil dikirim melalui aksi notifikasi Android."
                } else {
                    res.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim balasan langsung."
                }
            }
        )
    }

    fun analyzeMt5Image(uri: Uri, symbol: String, timeframe: String) {
        viewModelScope.launch {
            _mt5Busy.value = true
            _mt5Error.value = null
            try {
                val bitmap = withContext(Dispatchers.IO) { decodeBitmapFromUri(uri) }
                val (record, _) = aiEngine.analyzeMt5Chart(bitmap, symbol, timeframe)
                _latestMt5Analysis.value = record
                repository.saveMt5Analysis(record)
                _statusBanner.value = "Analisis $symbol ($timeframe) selesai & tersimpan."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "MT5 chart analysis failed", e)
                _mt5Error.value = aiEngine.formatFriendlyError(e)
            } finally {
                _mt5Busy.value = false
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun decodeBitmapFromUri(uri: Uri): Bitmap {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(appCtx.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = false
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            MediaStore.Images.Media.getBitmap(appCtx.contentResolver, uri)
        }
        val maxDim = 1600
        return if (raw.width > maxDim || raw.height > maxDim) {
            val scale = maxDim.toFloat() / maxOf(raw.width, raw.height).toFloat()
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else raw
    }

    fun deleteMessage(id: String) {
        viewModelScope.launch { repository.deleteMessage(id) }
    }

    fun deleteTask(id: String) {
        viewModelScope.launch { repository.deleteTask(id) }
    }

    fun deleteMt5Analysis(id: String) {
        viewModelScope.launch { repository.deleteMt5Analysis(id) }
    }

    override fun onCleared() {
        voiceManager.release()
        super.onCleared()
    }
}
