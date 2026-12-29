package com.example.services

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.InstalledAppInfo

class DeviceOperator(context: Context) {
    private val appContext = context.applicationContext

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun hasNotificationPermission(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun isAccessibilityEnabled(): Boolean {
        if (LuzzAccessibilityService.isConnected.value) return true
        val expected = ComponentName(appContext, LuzzAccessibilityService::class.java)
            .flattenToString()
        val enabledServices = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun isNotificationListenerEnabled(): Boolean {
        if (LuzzNotificationListenerService.isConnected.value) return true
        val expected = ComponentName(appContext, LuzzNotificationListenerService::class.java)
            .flattenToString()
        val listeners = Settings.Secure.getString(
            appContext.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return listeners.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
        val pm = appContext.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return try {
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == appContext.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
                    val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                    InstalledAppInfo(appName = label, packageName = pkg, icon = icon)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.appName.lowercase() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun launchAppByPackage(packageName: String): Result<String> {
        return try {
            val intent = appContext.packageManager.getLaunchIntentForPackage(packageName)
                ?: return Result.failure(IllegalStateException("Aplikasi ($packageName) tidak ditemukan di perangkat."))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
            Result.success("Membuka $packageName")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchAppByName(query: String): Result<String> {
        val normalized = query.trim().lowercase()
        when {
            "whatsapp" in normalized || normalized == "wa" -> return launchWhatsApp()
            "mt5" in normalized || "metatrader" in normalized -> return launchMt5()
            "youtube" in normalized -> return launchYouTube()
            "chrome" in normalized || "browser" in normalized -> return launchUrl("https://www.google.com")
            "pengaturan" in normalized || "settings" in normalized -> return openAndroidSettings()
        }
        val apps = getInstalledLaunchableApps()
        val match = apps.firstOrNull {
            it.appName.lowercase() == normalized ||
                it.appName.lowercase().contains(normalized) ||
                it.packageName.lowercase().contains(normalized)
        } ?: return Result.failure(IllegalStateException("Aplikasi \"$query\" tidak ditemukan atau belum terinstal."))
        return launchAppByPackage(match.packageName).map { "Membuka ${match.appName}" }
    }

    fun launchWhatsApp(): Result<String> {
        val pm = appContext.packageManager
        val pkg = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull {
            pm.getLaunchIntentForPackage(it) != null
        } ?: return Result.failure(IllegalStateException("WhatsApp tidak terinstal di perangkat ini."))
        return launchAppByPackage(pkg).map { "Membuka WhatsApp" }
    }

    fun launchMt5(): Result<String> {
        return launchAppByPackage("net.metaquotes.metatrader5")
            .map { "Membuka MetaTrader 5" }
            .recoverCatching {
                throw IllegalStateException("MetaTrader 5 belum terinstal di perangkat ini.")
            }
    }

    fun launchYouTube(): Result<String> {
        return launchAppByPackage("com.google.android.youtube")
            .map { "Membuka YouTube" }
            .recoverCatching {
                launchUrl("https://m.youtube.com").getOrThrow()
            }
    }

    fun searchYouTube(query: String): Result<String> {
        val encoded = Uri.encode(query.trim())
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
                setPackage("com.google.android.youtube")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            Result.success("Mencari \"$query\" di YouTube")
        } catch (_: ActivityNotFoundException) {
            launchUrl("https://www.youtube.com/results?search_query=$encoded")
                .map { "Membuka pencarian \"$query\" di browser" }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun searchGoogle(query: String): Result<String> {
        return try {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, query.trim())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            Result.success("Mencari \"$query\" di Google")
        } catch (_: Exception) {
            val encoded = Uri.encode(query.trim())
            launchUrl("https://www.google.com/search?q=$encoded")
                .map { "Membuka pencarian \"$query\" di Google" }
        }
    }

    fun launchUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        val url = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            Result.success("Membuka $url")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openAndroidSettings(): Result<String> = openIntent(
        Intent(Settings.ACTION_SETTINGS),
        "Membuka Pengaturan Android"
    )

    fun openAccessibilitySettings(): Result<String> = openIntent(
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
        "Membuka Pengaturan Aksesibilitas"
    )

    fun openNotificationListenerSettings(): Result<String> = openIntent(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        "Membuka Pengaturan Akses Notifikasi"
    )

    fun openAppDetailsSettings(): Result<String> = openIntent(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", appContext.packageName, null)
        },
        "Membuka Info Aplikasi LUZZ AI"
    )

    private fun openIntent(intent: Intent, successMessage: String): Result<String> = try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(intent)
        Result.success(successMessage)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun performGlobalHome(): Result<String> {
        val svc = LuzzAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Aktifkan Layanan Aksesibilitas LUZZ AI terlebih dahulu."))
        return if (svc.performHome()) Result.success("Kembali ke layar utama.")
        else Result.failure(IllegalStateException("Gagal menjalankan aksi Home."))
    }

    fun performGlobalBack(): Result<String> {
        val svc = LuzzAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Aktifkan Layanan Aksesibilitas LUZZ AI terlebih dahulu."))
        return if (svc.performBack()) Result.success("Menekan tombol kembali.")
        else Result.failure(IllegalStateException("Gagal menjalankan aksi Kembali."))
    }

    fun performGlobalRecents(): Result<String> {
        val svc = LuzzAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Aktifkan Layanan Aksesibilitas LUZZ AI terlebih dahulu."))
        return if (svc.performRecents()) Result.success("Membuka daftar aplikasi terbaru.")
        else Result.failure(IllegalStateException("Gagal membuka Recents."))
    }

    fun performScroll(down: Boolean): Result<String> {
        val svc = LuzzAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Aktifkan Layanan Aksesibilitas LUZZ AI terlebih dahulu."))
        val ok = if (down) svc.scrollForward() else svc.scrollBackward()
        return if (ok) Result.success(if (down) "Menggulir layar ke bawah." else "Menggulir layar ke atas.")
        else Result.failure(IllegalStateException("Tidak ditemukan elemen yang bisa digulir pada layar aktif."))
    }

    fun readScreenText(): Result<String> {
        val svc = LuzzAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Aktifkan Layanan Aksesibilitas LUZZ AI terlebih dahulu."))
        val text = svc.readVisibleScreenText()
        return if (text.isBlank()) Result.success("Tidak ada teks yang terbaca pada layar aktif.")
        else Result.success(text)
    }

    fun tapText(query: String): Result<String> {
        val svc = LuzzAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Aktifkan Layanan Aksesibilitas LUZZ AI terlebih dahulu."))
        return if (svc.tapByText(query)) Result.success("Mengetuk elemen \"$query\".")
        else Result.failure(IllegalStateException("Elemen \"$query\" tidak ditemukan atau tidak bisa diketuk."))
    }

    fun typeText(text: String): Result<String> {
        val svc = LuzzAccessibilityService.instance
            ?: return Result.failure(IllegalStateException("Aktifkan Layanan Aksesibilitas LUZZ AI terlebih dahulu."))
        return if (svc.typeIntoFocusedField(text)) Result.success("Mengetik teks ke kolom aktif.")
        else Result.failure(IllegalStateException("Tidak ada kolom teks yang aktif saat ini."))
    }
}
