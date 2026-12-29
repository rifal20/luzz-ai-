package com.example.data

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.drawable.Drawable
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class VoiceAssistantState(val labelId: String) {
    IDLE("Siaga"),
    LISTENING("Mendengarkan..."),
    THINKING("Berpikir..."),
    SPEAKING("Berbicara...")
}

enum class AgentActionType {
    OPEN_APP,
    OPEN_WHATSAPP,
    OPEN_MT5,
    OPEN_YOUTUBE,
    SEARCH_YOUTUBE,
    SEARCH_GOOGLE,
    OPEN_URL,
    OPEN_SETTINGS,
    GLOBAL_HOME,
    GLOBAL_BACK,
    GLOBAL_RECENTS,
    SCROLL_DOWN,
    SCROLL_UP,
    READ_SCREEN,
    TAP_TEXT,
    TYPE_TEXT,
    CHECK_WHATSAPP,
    REPLY_ONLY
}

data class AgentStepPlan(
    val action: AgentActionType,
    val target: String,
    val description: String,
    val needsConfirmation: Boolean = false
)

data class AgentExecutionPlan(
    val title: String,
    val replyIndonesian: String,
    val steps: List<AgentStepPlan>
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Pengguna LUZZ",
    val email: String = "",
    val aiProviderMode: String = "FIREBASE_GEMINI",
    val preferredModel: String = "gemini-4-hydrogen",
    val ttsEnabled: Boolean = true,
    val ttsSpeechRate: Double = 1.0,
    val wakePhraseEnabled: Boolean = false,
    val onboardingDone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val text: String = "",
    val channel: String = "chat",
    val modelUsed: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgentTaskRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val prompt: String = "",
    val status: String = "PENDING",
    val steps: List<String> = emptyList(),
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Mt5AnalysisRecord(
    @DocumentId val id: String = "",
    val symbol: String = "XAUUSD",
    val timeframe: String = "M5",
    val trend: String = "",
    val marketStructure: String = "",
    val supportLevels: String = "",
    val resistanceLevels: String = "",
    val supplyDemandZones: String = "",
    val liquidityNotes: String = "",
    val entryZone: String = "",
    val stopLossZone: String = "",
    val takeProfitZone: String = "",
    val invalidation: String = "",
    val confidence: String = "Sedang",
    val disclaimer: String = "Analisis ini bersifat edukatif berbasis AI visual, bukan sinyal atau saran finansial otomatis. LUZZ AI tidak membuka, mengubah, atau menutup posisi trading.",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class WaNotificationItem(
    val key: String,
    val packageName: String,
    val sender: String,
    val message: String,
    val timestampMs: Long,
    val replyIntent: PendingIntent?,
    val remoteInputs: List<RemoteInput>,
    val contentIntent: PendingIntent?,
    val canInlineReply: Boolean
)

data class InstalledAppInfo(
    val appName: String,
    val packageName: String,
    val icon: Drawable? = null
)

data class PendingConfirmation(
    val title: String,
    val message: String,
    val confirmLabel: String = "Ya, Lanjutkan",
    val onConfirm: () -> Unit
)
