package com.upbhulekh.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.upbhulekh.app.R
import com.upbhulekh.app.ui.MainActivity
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

data class MonitorAlertPrefs(
    val enabled: Boolean = false,
    val weekly: Boolean = false,
    val wifiOnly: Boolean = false
)

/**
 * Background periodic check for monitored Khatauni records.
 * Default is OFF; scheduled only when the user enables alerts.
 */
class KhatauniMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = loadPrefs(applicationContext)
        if (!prefs.enabled) return Result.success()

        val monitored = AppStore.loadMonitored(applicationContext)
        if (monitored.isEmpty()) return Result.success()

        BhulekhApi.init(applicationContext)
        var changedCount = 0
        val changedSummaries = mutableListOf<String>()

        var succeeded = 0
        val freshById = mutableMapOf<String, com.upbhulekh.app.data.MonitoredKhata>()

        monitored.forEachIndexed { idx, m ->
            if (idx > 0) delay(1500) // Polite spacing; never hammer upbhulekh.gov.in
            val live = runCatching {
                BhulekhApi.rorDetail(
                    m.district.code, m.tehsil.code, m.village.code,
                    m.khata, m.uniqueCode, forceRefresh = true
                )
            }.getOrNull()
            if (live != null) {
                succeeded++
                val diffs = AppStore.diffMonitored(m, live)
                if (diffs.isNotEmpty()) {
                    changedCount++
                    changedSummaries.add("खाता ${m.khata} (${m.village.hindi}): ${diffs.first()}")
                }
                freshById[m.id] = m.copy(
                    totalArea = AppStore.totalAreaOf(live),
                    ownerCount = live.owners.size,
                    khasraCount = live.khasraDetails.size,
                    chargeCount = live.chargeTexts.size,
                    pendingCaseCount = live.pendingCaseTexts.size,
                    remarkCount = live.remarks.size,
                    snapshotSignature = AppStore.signatureOf(live),
                    checkedAtMs = System.currentTimeMillis(),
                    lastChanges = diffs
                )
            }
        }

        if (succeeded == 0) return Result.retry()

        val latest = AppStore.loadMonitored(applicationContext)
        val merged = latest.map { current -> freshById[current.id] ?: current }
        AppStore.saveMonitored(applicationContext, merged)
        if (changedCount > 0) {
            postAlertNotification(applicationContext, changedCount, changedSummaries)
        }
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "khatauni_monitor_periodic"
        const val CHANNEL_ID = "khatauni_alerts"
        const val EXTRA_OPEN_MONITOR = "open_monitor_screen"
        private const val PREFS_NAME = "khatauni_monitor_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_WEEKLY = "weekly"
        private const val KEY_WIFI_ONLY = "wifi_only"
        private const val NOTIF_ID = 4101

        fun loadPrefs(context: Context): MonitorAlertPrefs {
            val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return MonitorAlertPrefs(
                enabled = sp.getBoolean(KEY_ENABLED, false),
                weekly = sp.getBoolean(KEY_WEEKLY, false),
                wifiOnly = sp.getBoolean(KEY_WIFI_ONLY, false)
            )
        }

        fun saveAndApply(context: Context, prefs: MonitorAlertPrefs) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, prefs.enabled)
                .putBoolean(KEY_WEEKLY, prefs.weekly)
                .putBoolean(KEY_WIFI_ONLY, prefs.wifiOnly)
                .apply()
            val wm = WorkManager.getInstance(context)
            if (!prefs.enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val intervalDays = if (prefs.weekly) 7L else 1L
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (prefs.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<KhatauniMonitorWorker>(intervalDays, TimeUnit.DAYS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "खतौनी बदलाव अलर्ट",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "मॉनिटर किए गए खातों में बदलाव मिलने पर सूचना"
                }
                nm.createNotificationChannel(channel)
            }
        }

        private fun postAlertNotification(
            context: Context,
            changedCount: Int,
            summaries: List<String>
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }
            ensureChannel(context)
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_MONITOR, true)
            }
            val pending = PendingIntent.getActivity(
                context,
                NOTIF_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val title = "खतौनी अलर्ट: $changedCount खाते में बदलाव!"
            val body = summaries.take(4).joinToString("\n")
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_khatauni)
                .setContentTitle(title)
                .setContentText(summaries.firstOrNull().orEmpty())
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setGroup(CHANNEL_ID)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIF_ID, notification)
        }
    }
}
