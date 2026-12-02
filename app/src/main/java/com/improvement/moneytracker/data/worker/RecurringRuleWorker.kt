package com.improvement.moneytracker.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.improvement.moneytracker.domain.usecase.ApplyRecurringRulesUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class RecurringRuleWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val applyRecurringRulesUseCase: ApplyRecurringRulesUseCase
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        applyRecurringRulesUseCase()
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "moneytracker_recurring_rules_periodic"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RecurringRuleWorker>(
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
