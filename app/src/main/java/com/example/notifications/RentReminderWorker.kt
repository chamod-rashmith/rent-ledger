package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AppPreferences
import com.example.data.AppPreferencesRepository
import com.example.data.RentLedgerRepository
import com.example.domain.LedgerDate
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

private const val NOTIF_WORKER_TAG = "RentReminderWorker"

/**
 * Daily background worker scheduled via Jetpack WorkManager.
 *
 * Fetches the authenticated landlord's latest Firestore snapshot (using offline cache when
 * disconnected), computes overdue/due-soon rent and expiring lease alerts against the user's
 * configured notice windows, and posts concise summary notifications.
 */
class RentReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val preferences = runCatching {
            AppPreferencesRepository(applicationContext).preferencesFlow.first()
        }.getOrNull() ?: return Result.success()

        if (!preferences.notificationsEnabled) return Result.success()
        if (!LedgerNotificationHelper.canPostNotifications(applicationContext)) {
            return Result.success()
        }

        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (uid.isNullOrBlank()) return Result.success()

        return try {
            val repository = RentLedgerRepository(applicationContext)
            val snapshot = repository.fetchLedgerSnapshotOnce(uid)
            val today = LedgerDate.today()

            val overdueAlerts = RentLedgerRepository.computeOverdueAndDueSoonAlerts(
                snapshot = snapshot,
                today = today,
                dueSoonWindowDays = preferences.dueSoonWindowDays,
            )
            val expiringLeases = RentLedgerRepository.computeExpiringLeaseAlerts(
                snapshot = snapshot,
                today = today,
                leaseExpiryWindowDays = preferences.leaseExpiryWindowDays,
            )

            val digest = NotificationDigestBuilder.build(
                overdueAlerts = overdueAlerts,
                expiringLeaseAlerts = expiringLeases,
                preferences = preferences,
            )
            LedgerNotificationHelper.postLedgerDigest(applicationContext, digest)
            Result.success()
        } catch (e: Exception) {
            Log.w(NOTIF_WORKER_TAG, "Daily reminder check failed; retrying if allowed", e)
            if (runAttemptCount < 3) Result.retry() else Result.success()
        }
    }
}

/**
 * Manages the unique daily [PeriodicWorkRequestBuilder] schedule in Jetpack WorkManager.
 * Uses battery-friendly periodic work (no exact-alarm permission required).
 */
object RentReminderScheduler {
    const val UNIQUE_DAILY_REMINDER_WORK = "rent_ledger_daily_reminders"

    fun syncSchedule(context: Context, preferences: AppPreferences) {
        val workManager = runCatching { WorkManager.getInstance(context.applicationContext) }
            .getOrNull() ?: return

        if (!preferences.notificationsEnabled) {
            workManager.cancelUniqueWork(UNIQUE_DAILY_REMINDER_WORK)
            return
        }

        LedgerNotificationHelper.ensureNotificationChannels(context.applicationContext)

        val initialDelayMs = computeInitialDelayMillis(
            nowMillis = System.currentTimeMillis(),
            targetHour = preferences.reminderHour,
        )

        val request = PeriodicWorkRequestBuilder<RentReminderWorker>(
            repeatInterval = 24L,
            repeatIntervalTimeUnit = TimeUnit.HOURS,
        )
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_DAILY_REMINDER_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    /**
     * Computes milliseconds until the next occurrence of [targetHour]:00 in [timeZone].
     * Always returns a strictly positive delay in `(0, 24h]`.
     */
    fun computeInitialDelayMillis(
        nowMillis: Long,
        targetHour: Int,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val safeHour = targetHour.coerceIn(0, 23)
        val target = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (target.timeInMillis - nowMillis).coerceAtLeast(1_000L)
    }
}
