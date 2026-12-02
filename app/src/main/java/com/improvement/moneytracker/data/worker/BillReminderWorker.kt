package com.improvement.moneytracker.data.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.improvement.moneytracker.core.datastore.MoneySettingsDataStore
import com.improvement.moneytracker.core.model.BillStatus
import com.improvement.moneytracker.data.local.BillDao
import com.improvement.moneytracker.data.local.toModel
import com.improvement.moneytracker.domain.CalendarUtils
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Periodic background worker that checks upcoming and overdue bills
 * and dispatches a local reminder notification when bill reminders are enabled.
 */
@HiltWorker
class BillReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val billDao: BillDao,
    private val settingsDataStore: MoneySettingsDataStore
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val settings = settingsDataStore.getSnapshotOnce()
        if (!settings.billRemindersEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val today = CalendarUtils.todayEpochDay()
        val cycleKey = CalendarUtils.currentCycleKey(
            cycleStartDay = settings.budgetCycleStartDay,
            todayEpochDay = today,
            payCycleMode = settings.payCycleMode
        )
        val bills = billDao.getAllActiveBillsOnce()
            .map { it.toModel() }
            .filter { it.ledgerId == settings.activeLedgerId }

        val attentionBills = bills.filter { bill ->
            val (status, _) = CalendarUtils.evaluateBillStatus(
                bill = bill,
                currentCycleKey = cycleKey,
                cycleStartDay = settings.budgetCycleStartDay,
                todayEpochDay = today,
                payCycleMode = settings.payCycleMode
            )
            status == BillStatus.DUE_SOON || status == BillStatus.OVERDUE
        }

        if (attentionBills.isEmpty()) return Result.success()

        ensureChannel()
        val totalMinor = attentionBills.sumOf { it.amountMinor }
        val symbol = if (settings.currencyCode == "PHP") "₱" else "${settings.currencyCode} "
        val title = if (attentionBills.size == 1) {
            "Bill reminder: ${attentionBills.first().name}"
        } else {
            "${attentionBills.size} bills due soon"
        }
        val body = "Total due: $symbol${"%,.2f".format(totalMinor / 100.0)} — tap MoneyTracker to review or mark paid."

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        return Result.success()
    }

    private fun ensureChannel() {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Bill & Subscription Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Reminders for upcoming and overdue bills"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "moneytracker_bill_reminders_periodic"
        private const val CHANNEL_ID = "moneytracker_bill_reminders"
        private const val NOTIFICATION_ID = 4102

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<BillReminderWorker>(
                12L,
                TimeUnit.HOURS
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
