package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppPreferences
import com.example.domain.CurrencyConfig
import com.example.domain.CurrencyFormat
import com.example.domain.ExpiringLeaseAlert
import com.example.domain.OverdueRentAlert
import com.example.ui.ROUTE_ALERTS
import java.util.Locale
import kotlin.math.abs

data class NotificationDigestItem(
    val title: String,
    val summary: String,
    val lines: List<String>,
)

data class LedgerNotificationDigest(
    val rentAlert: NotificationDigestItem? = null,
    val leaseAlert: NotificationDigestItem? = null,
) {
    val hasAny: Boolean get() = rentAlert != null || leaseAlert != null
}

/**
 * Pure Kotlin formatter that converts RentLedger alerts into concise, currency-aware
 * Android notification digests (suitable for both production posting and JVM unit testing).
 */
object NotificationDigestBuilder {
    fun build(
        overdueAlerts: List<OverdueRentAlert>,
        expiringLeaseAlerts: List<ExpiringLeaseAlert>,
        preferences: AppPreferences,
        locale: Locale = Locale.getDefault(),
    ): LedgerNotificationDigest {
        val currency = preferences.currency

        val rentDigest = if (preferences.notifyOverdueRent && overdueAlerts.isNotEmpty()) {
            val overdueList = overdueAlerts.filter { it.isOverdue }
            val dueSoonList = overdueAlerts.filter { !it.isOverdue }
            val totalOutstandingCents = overdueAlerts.sumOf { it.entry.remainingCents }
            val formattedTotal = CurrencyFormat.formatCents(
                cents = totalOutstandingCents,
                locale = locale,
                currency = currency,
            )

            val title = when {
                overdueList.isNotEmpty() && dueSoonList.isNotEmpty() ->
                    "${overdueList.size} overdue • ${dueSoonList.size} due soon"
                overdueList.isNotEmpty() ->
                    if (overdueList.size == 1) "1 overdue rent payment" else "${overdueList.size} overdue rent payments"
                else ->
                    if (dueSoonList.size == 1) "1 rent payment due soon" else "${dueSoonList.size} rent payments due soon"
            }

            val lines = overdueAlerts.take(5).map { alert ->
                val amount = CurrencyFormat.formatCents(
                    cents = alert.entry.remainingCents,
                    locale = locale,
                    currency = currency,
                )
                val timing = when {
                    alert.isOverdue && alert.entry.daysOverdue > 0 -> "${alert.entry.daysOverdue}d overdue"
                    alert.isOverdue -> "overdue"
                    alert.entry.daysUntilDue <= 0 -> "due today"
                    else -> "due in ${alert.entry.daysUntilDue}d"
                }
                "${alert.entry.lease.tenantName} (${alert.entry.unit.unitLabel}) — $amount • $timing"
            }

            NotificationDigestItem(
                title = title,
                summary = "$formattedTotal pending across ${overdueAlerts.size} unit${if (overdueAlerts.size == 1) "" else "s"}",
                lines = lines,
            )
        } else {
            null
        }

        val leaseDigest = if (preferences.notifyExpiringLeases && expiringLeaseAlerts.isNotEmpty()) {
            val count = expiringLeaseAlerts.size
            val title = if (count == 1) "1 lease expiring soon" else "$count leases expiring soon"
            val lines = expiringLeaseAlerts.take(5).map { alert ->
                val timing = when {
                    alert.daysRemaining <= 0 -> "ends today"
                    alert.daysRemaining == 1 -> "ends in 1 day"
                    else -> "ends in ${alert.daysRemaining} days"
                }
                "${alert.lease.tenantName} (${alert.property.name} • ${alert.unit.unitLabel}) — $timing"
            }
            val firstLine = lines.first()
            val summary = if (count == 1) firstLine else "$firstLine + ${count - 1} more"
            NotificationDigestItem(
                title = title,
                summary = summary,
                lines = lines,
            )
        } else {
            null
        }

        return LedgerNotificationDigest(
            rentAlert = rentDigest,
            leaseAlert = leaseDigest,
        )
    }
}

object LedgerNotificationHelper {
    const val CHANNEL_RENT_ALERTS = "rent_due_overdue_alerts"
    const val CHANNEL_LEASE_ALERTS = "expiring_lease_reminders"
    const val EXTRA_START_DESTINATION = "extra_start_destination"

    const val NOTIFICATION_ID_RENT = 4101
    const val NOTIFICATION_ID_LEASE = 4102
    const val NOTIFICATION_ID_TEST = 4199

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val rentChannel = NotificationChannel(
            CHANNEL_RENT_ALERTS,
            context.getString(R.string.notification_channel_rent_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_rent_desc)
        }

        val leaseChannel = NotificationChannel(
            CHANNEL_LEASE_ALERTS,
            context.getString(R.string.notification_channel_lease_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_lease_desc)
        }

        manager.createNotificationChannel(rentChannel)
        manager.createNotificationChannel(leaseChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        return hasNotificationPermission(context) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun createOpenAlertsPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_START_DESTINATION, ROUTE_ALERTS)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    @SuppressLint("MissingPermission")
    fun postLedgerDigest(
        context: Context,
        digest: LedgerNotificationDigest,
    ): Int {
        if (!canPostNotifications(context) || !digest.hasAny) return 0
        ensureNotificationChannels(context)

        val nm = NotificationManagerCompat.from(context)
        var postedCount = 0

        digest.rentAlert?.let { item ->
            val inbox = NotificationCompat.InboxStyle()
                .setBigContentTitle(item.title)
                .setSummaryText(item.summary)
            item.lines.forEach { inbox.addLine(it) }

            val notification = NotificationCompat.Builder(context, CHANNEL_RENT_ALERTS)
                .setSmallIcon(R.drawable.ic_notification_ledger)
                .setContentTitle(item.title)
                .setContentText(item.summary)
                .setStyle(inbox)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(createOpenAlertsPendingIntent(context, NOTIFICATION_ID_RENT))
                .setAutoCancel(true)
                .build()

            nm.notify(NOTIFICATION_ID_RENT, notification)
            postedCount += 1
        }

        digest.leaseAlert?.let { item ->
            val inbox = NotificationCompat.InboxStyle()
                .setBigContentTitle(item.title)
                .setSummaryText(item.summary)
            item.lines.forEach { inbox.addLine(it) }

            val notification = NotificationCompat.Builder(context, CHANNEL_LEASE_ALERTS)
                .setSmallIcon(R.drawable.ic_notification_ledger)
                .setContentTitle(item.title)
                .setContentText(item.summary)
                .setStyle(inbox)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(createOpenAlertsPendingIntent(context, NOTIFICATION_ID_LEASE))
                .setAutoCancel(true)
                .build()

            nm.notify(NOTIFICATION_ID_LEASE, notification)
            postedCount += 1
        }

        return postedCount
    }

    @SuppressLint("MissingPermission")
    fun postTestNotification(
        context: Context,
        currency: CurrencyConfig,
    ): Boolean {
        if (!canPostNotifications(context)) return false
        ensureNotificationChannels(context)

        val sampleAmount = CurrencyFormat.formatCents(125_000L, currency = currency)
        val notification = NotificationCompat.Builder(context, CHANNEL_RENT_ALERTS)
            .setSmallIcon(R.drawable.ic_notification_ledger)
            .setContentTitle(context.getString(R.string.notification_test_title))
            .setContentText(context.getString(R.string.notification_test_body_fmt, sampleAmount))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(createOpenAlertsPendingIntent(context, NOTIFICATION_ID_TEST))
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_TEST, notification)
        return true
    }

    fun openSystemNotificationSettings(context: Context): Boolean {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
