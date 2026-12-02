package com.improvement.moneytracker

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.improvement.moneytracker.data.local.DatabaseInitializer
import com.improvement.moneytracker.data.worker.BillReminderWorker
import com.improvement.moneytracker.data.worker.RecurringRuleWorker
import com.improvement.moneytracker.domain.usecase.ApplyRecurringRulesUseCase
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MoneyTrackerApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var databaseInitializer: DatabaseInitializer

    @Inject
    lateinit var applyRecurringRulesUseCase: ApplyRecurringRulesUseCase

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            databaseInitializer.ensureInitialized()
            applyRecurringRulesUseCase()
        }
        BillReminderWorker.schedule(this)
        RecurringRuleWorker.schedule(this)
    }
}
