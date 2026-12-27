package com.sirezhakrutoi.fyp.domain

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sirezhakrutoi.fyp.MainActivity
import com.sirezhakrutoi.fyp.R
import java.util.concurrent.TimeUnit

/**
 * Per-notification-type icon registry so future notification categories
 * (e.g. parametric transformer, expeditions, daily reset) can define their own icons cleanly.
 */
enum class FypNotificationType(@DrawableRes val smallIconRes: Int) {
    RESIN(R.drawable.ic_notif_resin),
}

/**
 * Schedules recalculated OneTimeWorkRequest alerts at 160 and 200 resin
 * (avoids Doze drift of periodic workers; re-scheduled on every resin change or backup restore).
 */
object ResinNotificationScheduler {
    const val CHANNEL_ID = "fyp_resin_alerts"
    const val WORK_160 = "resin_notify_160"
    const val WORK_200 = "resin_notify_200"
    const val KEY_THRESHOLD = "threshold"
    const val KEY_LANG = "lang"
    const val EXTRA_NOTIFICATION_TAB = "com.sirezhakrutoi.fyp.EXTRA_NOTIFICATION_TAB"

    /** Builds a clean single-top launch Intent opening MainActivity on the requested tab. */
    fun buildLaunchIntent(context: Context, targetTab: String = "plan"): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_TAB, targetTab)
        }
    }

    /** Builds an immutable PendingIntent so tapping any FYP notification reliably opens the app. */
    fun buildLaunchPendingIntent(
        context: Context,
        requestCode: Int,
        targetTab: String = "plan",
    ): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(
            context,
            requestCode,
            buildLaunchIntent(context, targetTab),
            flags,
        )
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Смола FYP (ИНП)",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Уведомления о достижении 160 и 200 Первородной смолы"
        }
        nm.createNotificationChannel(ch)
    }

    fun cancelAll(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(WORK_160)
        wm.cancelUniqueWork(WORK_200)
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(160)
        nm.cancel(200)
    }

    fun reschedule(
        context: Context,
        enabled: Boolean,
        savedResin: Int,
        savedAtMs: Long,
        lang: String,
    ) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_160)
            wm.cancelUniqueWork(WORK_200)
            return
        }
        ensureChannel(context)
        val snap = ResinCalculator.compute(savedResin, savedAtMs, System.currentTimeMillis())

        if (snap.minutesTo160 > 0L) {
            val req160 = OneTimeWorkRequestBuilder<ResinAlertWorker>()
                .setInitialDelay(snap.minutesTo160, TimeUnit.MINUTES)
                .setInputData(Data.Builder().putInt(KEY_THRESHOLD, 160).putString(KEY_LANG, lang).build())
                .build()
            wm.enqueueUniqueWork(WORK_160, ExistingWorkPolicy.REPLACE, req160)
        } else {
            wm.cancelUniqueWork(WORK_160)
        }

        if (snap.minutesTo200 > 0L) {
            val req200 = OneTimeWorkRequestBuilder<ResinAlertWorker>()
                .setInitialDelay(snap.minutesTo200, TimeUnit.MINUTES)
                .setInputData(Data.Builder().putInt(KEY_THRESHOLD, 200).putString(KEY_LANG, lang).build())
                .build()
            wm.enqueueUniqueWork(WORK_200, ExistingWorkPolicy.REPLACE, req200)
        } else {
            wm.cancelUniqueWork(WORK_200)
        }
    }
}

class ResinAlertWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val threshold = inputData.getInt(ResinNotificationScheduler.KEY_THRESHOLD, 200)
        val lang = inputData.getString(ResinNotificationScheduler.KEY_LANG) ?: "ru"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        ResinNotificationScheduler.ensureChannel(applicationContext)
        val title = if (lang == "ru") "FYP: Смола достигла $threshold / 200" else "FYP: Resin reached $threshold / 200"
        val body = if (lang == "ru") {
            if (threshold >= 200) "Первородная смола заполнена — пора слить в данж или сделать густую."
            else "Накоплено 160 смолы — хватает на 4 густых или 8 заходов."
        } else {
            if (threshold >= 200) "Original Resin is capped at 200/200."
            else "160 Original Resin ready to spend."
        }

        val tapIntent = ResinNotificationScheduler.buildLaunchPendingIntent(
            context = applicationContext,
            requestCode = threshold,
            targetTab = "plan",
        )

        val notif = NotificationCompat.Builder(applicationContext, ResinNotificationScheduler.CHANNEL_ID)
            .setSmallIcon(FypNotificationType.RESIN.smallIconRes)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(tapIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(threshold, notif)
        return Result.success()
    }
}
