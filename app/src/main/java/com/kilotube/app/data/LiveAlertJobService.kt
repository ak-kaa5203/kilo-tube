package com.kilotube.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.kilotube.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lightweight zero-dependency JobService checking subscribed live streams every 30 minutes.
 * Notifies only once per live video ID and opens directly inside KiloTube on tap.
 */
class LiveAlertJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        val ctx = applicationContext
        if (!AppSettingsManager.settings.value.liveAlertsEnabled) {
            jobFinished(params, false)
            return false
        }
        SessionManager.init(ctx)
        val session = SessionManager.session.value
        if (!session.isLoggedIn) {
            jobFinished(params, false)
            return false
        }

        serviceScope.launch {
            try {
                val res = InnerTubeClient.fetchSubscribedLiveFeed(session, continuationToken = null)
                val liveItems = res.getOrNull()?.items.orEmpty()
                if (liveItems.isNotEmpty()) {
                    val prefs = ctx.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE)
                    val notified = prefs.getStringSet(KEY_NOTIFIED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
                    val newLives = liveItems.filter { item ->
                        val vid = YouTubeExtrasApi.extractVideoId(item.url)
                        vid != null && vid !in notified
                    }.take(3)

                    if (newLives.isNotEmpty()) {
                        ensureChannel(ctx)
                        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        newLives.forEachIndexed { idx, live ->
                            val vid = YouTubeExtrasApi.extractVideoId(live.url) ?: return@forEachIndexed
                            notified.add(vid)
                            val openIntent = Intent(ctx, MainActivity::class.java).apply {
                                action = Intent.ACTION_VIEW
                                data = Uri.parse(live.url)
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                            val pi = PendingIntent.getActivity(
                                ctx,
                                vid.hashCode(),
                                openIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            val notif = NotificationCompat.Builder(ctx, CHANNEL_ID)
                                .setSmallIcon(android.R.drawable.presence_video_online)
                                .setContentTitle("LIVE: ${live.uploaderName}")
                                .setContentText(live.title)
                                .setAutoCancel(true)
                                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                                .setContentIntent(pi)
                                .build()
                            nm.notify(NOTIF_BASE_ID + idx + (vid.hashCode() and 0xFF), notif)
                        }
                        // Cap stored IDs to avoid unbounded prefs growth
                        val capped = if (notified.size > 120) notified.toList().takeLast(80).toSet() else notified
                        prefs.edit().putStringSet(KEY_NOTIFIED_IDS, capped).apply()
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "Live check skipped: ${e.message}")
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    companion object {
        private const val TAG = "KiloTubeLiveAlert"
        private const val JOB_ID = 4401
        private const val CHANNEL_ID = "kilotube_live_alerts"
        private const val PREFS_NOTIFIED = "kilotube_live_alert_prefs"
        private const val KEY_NOTIFIED_IDS = "notified_live_ids"
        private const val NOTIF_BASE_ID = 9200
        private const val INTERVAL_MS = 30L * 60L * 1000L // 30 minutes

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            val component = ComponentName(context, LiveAlertJobService::class.java)
            val info = JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(INTERVAL_MS)
                .setPersisted(false)
                .build()
            scheduler.schedule(info)
            Log.d(TAG, "LiveAlertJobService scheduled (every 30m)")
        }

        fun cancel(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            scheduler.cancel(JOB_ID)
            Log.d(TAG, "LiveAlertJobService cancelled")
        }

        private fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID,
                        "Live Subscriptions",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Notifikasi saat channel yang kamu subscribe mulai live"
                    }
                    nm.createNotificationChannel(ch)
                }
            }
        }
    }
}
