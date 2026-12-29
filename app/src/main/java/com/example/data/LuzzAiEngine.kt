package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "LuzzAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

private const val SYSTEM_PROMPT_INDONESIAN = """
Kamu adalah LUZZ AI, asisten pribadi Android berbahasa Indonesia yang cerdas, elegan, singkat, jelas, dan jujur.
Aturan penting:
1. Selalu jawab dalam Bahasa Indonesia yang alami dan sopan.
2. Jika diminta mengoperasikan HP (buka aplikasi, WhatsApp, YouTube, MT5, cari Google, scroll, kembali, home), jelaskan dengan ringkas dan jujur batas izin Android.
3. Jangan pernah berpura-pura telah mengirim pesan WhatsApp atau mengeksekusi transaksi finansial.
4. Untuk trading/MT5, kamu hanya asisten analisis edukatif, bukan bot trading otomatis. Jangan pernah menjamin profit.
5. Gunakan jawaban yang padat agar nyaman dibacakan dengan Text-to-Speech.
"""

class LuzzAiEngine {

    private fun thinkingLevelFor(modelName: String): ThinkingLevel =
        if (modelName == "gemini-3.5-flash-lite") ThinkingLevel.MINIMAL else ThinkingLevel.LOW

    private fun createChatModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(SYSTEM_PROMPT_INDONESIAN) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = thinkingLevelFor(modelName)
                }
            }
        )

    private val planSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Judul singkat tugas dalam bahasa Indonesia"),
            "replyIndonesian" to Schema.string(description = "Balasan alami LUZZ AI dalam bahasa Indonesia"),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "action" to Schema.enumeration(
                            values = AgentActionType.entries.map { it.name },
                            description = "Jenis tindakan perangkat"
                        ),
                        "target" to Schema.string(description = "Nama aplikasi, kueri pencarian, URL, atau teks sasaran"),
                        "description" to Schema.string(description = "Penjelasan langkah dalam bahasa Indonesia"),
                        "needsConfirmation" to Schema.boolean(description = "True jika tindakan sensitif")
                    )
                ),
                description = "Urutan langkah eksekusi"
            )
        )
    )

    private val mt5Schema = Schema.obj(
        properties = mapOf(
            "trend" to Schema.string(description = "Arah tren utama chart"),
            "marketStructure" to Schema.string(description = "Penjelasan struktur pasar HH/HL/LH/LL/BOS/CHoCH"),
            "supportLevels" to Schema.string(description = "Area support potensial"),
            "resistanceLevels" to Schema.string(description = "Area resistance potensial"),
            "supplyDemandZones" to Schema.string(description = "Zona supply dan demand yang terlihat"),
            "liquidityNotes" to Schema.string(description = "Catatan liquidity sweep dan potensi breakout"),
            "entryZone" to Schema.string(description = "Zona potensi entry jika data cukup, atau keterangan data kurang"),
            "stopLossZone" to Schema.string(description = "Zona referensi stop loss logis atau keterangan data kurang"),
            "takeProfitZone" to Schema.string(description = "Zona referensi take profit logis atau keterangan data kurang"),
            "invalidation" to Schema.string(description = "Kondisi invalidasi dan faktor ketidakpastian"),
            "confidence" to Schema.string(description = "Rendah / Sedang / Cukup Tinggi berdasarkan kejelasan gambar"),
            "disclaimer" to Schema.string(description = "Penafian risiko finansial dalam bahasa Indonesia")
        )
    )

    private fun createStructuredModel(modelName: String, schema: Schema): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(SYSTEM_PROMPT_INDONESIAN) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = thinkingLevelFor(modelName)
                }
            }
        )

    private val fallbackChatModel by lazy { createChatModel("gemini-3.5-flash-lite") }
    private val primaryPlanModel by lazy { createStructuredModel("gemini-4-hydrogen", planSchema) }
    private val fallbackPlanModel by lazy { createStructuredModel("gemini-3.5-flash-lite", planSchema) }
    private val primaryMt5Model by lazy { createStructuredModel("gemini-4-hydrogen", mt5Schema) }
    private val fallbackMt5Model by lazy { createStructuredModel("gemini-3.5-flash-lite", mt5Schema) }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        primaryModelName: String,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): Pair<T, String> {
        if (primaryModelName == "gemini-3.5-flash-lite") {
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) } to "gemini-3.5-flash-lite"
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) } to primaryModelName
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) } to "gemini-3.5-flash-lite"
    }

    suspend fun streamChatReply(
        preferredModel: String,
        history: List<ChatMessage>,
        userPrompt: String,
        extraContext: String = "",
        onPartial: (String) -> Unit
    ): Pair<String, String> {
        val resolvedName = if (preferredModel in setOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash")) {
            preferredModel
        } else {
            "gemini-4-hydrogen"
        }
        val primary = createChatModel(resolvedName)
        val chatHistory: List<Content> = history.takeLast(14).map { msg ->
            val role = if (msg.role == "assistant") "model" else "user"
            content(role) { text(msg.text) }
        }
        val composedPrompt = if (extraContext.isBlank()) {
            userPrompt
        } else {
            "$userPrompt\n\n[Konteks perangkat saat ini]\n$extraContext"
        }
        return runWithFallback(primary, resolvedName, fallbackChatModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val sb = StringBuilder()
            chat.sendMessageStream(composedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onPartial(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun planAgentTask(prompt: String): Pair<AgentExecutionPlan, String> {
        val instruction = """
            Pecah permintaan pengguna Indonesia berikut menjadi rencana eksekusi langkah-langkah perangkat Android yang realistis.
            Perintah pengguna: "$prompt"
            Gunakan aksi yang tersedia: OPEN_APP, OPEN_WHATSAPP, OPEN_MT5, OPEN_YOUTUBE, SEARCH_YOUTUBE, SEARCH_GOOGLE, OPEN_URL, OPEN_SETTINGS, GLOBAL_HOME, GLOBAL_BACK, GLOBAL_RECENTS, SCROLL_DOWN, SCROLL_UP, READ_SCREEN, TAP_TEXT, TYPE_TEXT, CHECK_WHATSAPP, REPLY_ONLY.
            Jika hanya pertanyaan percakapan biasa tanpa perintah aplikasi, gunakan satu langkah REPLY_ONLY.
            Berikan needsConfirmation=true untuk tindakan sensitif atau berisiko.
        """.trimIndent()

        val (jsonText, modelUsed) = runWithFallback(primaryPlanModel, "gemini-4-hydrogen", fallbackPlanModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(instruction).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val obj = JSONObject(jsonText)
        val title = obj.optString("title", "Tugas LUZZ AI")
        val reply = obj.optString("replyIndonesian", "Baik, saya siapkan langkahnya.")
        val stepsArr = obj.optJSONArray("steps")
        val steps = buildList {
            if (stepsArr != null) {
                for (i in 0 until stepsArr.length()) {
                    val s = stepsArr.getJSONObject(i)
                    val actionStr = s.optString("action", "REPLY_ONLY")
                    val action = AgentActionType.entries.firstOrNull { it.name == actionStr }
                        ?: AgentActionType.REPLY_ONLY
                    add(
                        AgentStepPlan(
                            action = action,
                            target = s.optString("target", ""),
                            description = s.optString("description", action.name),
                            needsConfirmation = s.optBoolean("needsConfirmation", false)
                        )
                    )
                }
            }
        }.ifEmpty {
            listOf(AgentStepPlan(AgentActionType.REPLY_ONLY, "", "Menjawab permintaan pengguna."))
        }
        return AgentExecutionPlan(title = title, replyIndonesian = reply, steps = steps) to modelUsed
    }

    suspend fun draftWhatsAppReply(
        sender: String,
        message: String,
        userInstruction: String
    ): Pair<String, String> {
        val prompt = """
            Buatkan 1 draf balasan WhatsApp singkat, sopan, dan alami dalam bahasa Indonesia.
            Pengirim: $sender
            Pesan masuk: "$message"
            Arahan pengguna: "$userInstruction"
            Kembalikan hanya teks balasan siap kirim tanpa tanda kutip berlebih atau pembuka.
        """.trimIndent()
        return runWithFallback(createChatModel("gemini-3.5-flash-lite"), "gemini-3.5-flash-lite", fallbackChatModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val d = chunk.text
                if (!d.isNullOrEmpty()) sb.append(d)
            }
            sb.toString().trim()
        }
    }

    suspend fun analyzeMt5Chart(
        bitmap: Bitmap,
        symbol: String,
        timeframe: String
    ): Pair<Mt5AnalysisRecord, String> {
        val prompt = content {
            image(bitmap)
            text(
                """
                Analisis gambar chart MetaTrader 5 ini secara objektif dalam Bahasa Indonesia.
                Simbol target pengguna: $symbol
                Timeframe target pengguna: $timeframe
                Identifikasi struktur pasar, tren, area support/resistance, supply & demand, potensi liquidity sweep/breakout, serta zona potensi entry/SL/TP HANYA jika harga/label terlihat cukup jelas pada gambar.
                Jika gambar bukan chart trading atau harga tidak terbaca jelas, nyatakan secara jujur bahwa data visual tidak mencukupi dan set confidence="Rendah".
                Sertakan selalu disclaimer bahwa ini bukan bot trading otomatis atau jaminan profit.
                """.trimIndent()
            )
        }

        val (jsonText, modelUsed) = runWithFallback(primaryMt5Model, "gemini-4-hydrogen", fallbackMt5Model) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val obj = JSONObject(jsonText)
        val record = Mt5AnalysisRecord(
            symbol = symbol.ifBlank { "XAUUSD" },
            timeframe = timeframe.ifBlank { "M5" },
            trend = obj.optString("trend", "Tidak dapat dipastikan"),
            marketStructure = obj.optString("marketStructure", "Informasi struktur belum mencukupi."),
            supportLevels = obj.optString("supportLevels", "-"),
            resistanceLevels = obj.optString("resistanceLevels", "-"),
            supplyDemandZones = obj.optString("supplyDemandZones", "-"),
            liquidityNotes = obj.optString("liquidityNotes", "-"),
            entryZone = obj.optString("entryZone", "Menunggu konfirmasi visual yang lebih jelas"),
            stopLossZone = obj.optString("stopLossZone", "-"),
            takeProfitZone = obj.optString("takeProfitZone", "-"),
            invalidation = obj.optString("invalidation", "Selalu kelola risiko dan validasi ulang di chart MT5 Anda."),
            confidence = obj.optString("confidence", "Sedang"),
            disclaimer = obj.optString(
                "disclaimer",
                "Analisis edukatif berbasis AI visual, bukan saran finansial atau eksekusi trading otomatis."
            )
        )
        return record to modelUsed
    }

    fun formatFriendlyError(e: Exception): String {
        val msg = e.localizedMessage.orEmpty()
        val lower = msg.lowercase()
        return when {
            "app check" in lower || "403" in lower ->
                "Akses AI ditolak (App Check/403). Pastikan koneksi Firebase aktif dan token debug terpasang."
            "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                "Kuota atau batas permintaan AI sedang penuh (429). Silakan tunggu sebentar lalu coba lagi."
            "503" in lower || "unavailable" in lower || "overloaded" in lower ->
                "Layanan model AI sedang padat (503). Coba ulang beberapa saat lagi."
            e is TimeoutCancellationException ->
                "Waktu permintaan AI habis. Periksa koneksi internet Anda lalu coba lagi."
            else -> msg.ifBlank { "Terjadi gangguan saat menghubungi layanan AI." }
        }
    }
}
